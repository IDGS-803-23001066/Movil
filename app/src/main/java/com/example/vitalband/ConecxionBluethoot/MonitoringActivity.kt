package com.example.vitalband.ConecxionBluethoot

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.telephony.SmsManager
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.vitalband.R

// OkHttp para persistencia asíncrona hacia la API de .NET
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response

import org.json.JSONObject
import java.io.IOException
import java.util.UUID

@SuppressLint("MissingPermission")
class MonitoringActivity : AppCompatActivity(), OverlayUiCallback {

    private val TAG = "VitalBandMonitor"
    private val httpClient = OkHttpClient()

    // URL Base de tu API Gateway o Servidor Local en .NET
    private val NET_API_URL = "https://tu-api-dotnet.azurewebsites.net/api/Biometric"

    private lateinit var tvBPM: TextView
    private lateinit var tvFingerStatus: TextView
    private lateinit var tvGiroscopio: TextView
    private lateinit var btnAlternarMotor: Button
    private lateinit var btnControlBluetooth: Button
    private lateinit var listviewDispositivos: ListView
    private lateinit var btnEmergencia: Button

    private val listaDispositivosRaw = ArrayList<BluetoothDevice>()
    private val listaNombresMostrar = ArrayList<String>()
    private lateinit var adapterLista: ArrayAdapter<String>

    private lateinit var bleGattManager: BluetoothLEGatt
    private var motorEncendido = 0
    private var estaConectadoBLE = false

    // Datos transaccionales recuperados del Onboarding previo
    private var tokenSesion: String = ""
    private var pacienteId: Int = -1
    private var telefonoEmergencia: String = "4771234567" // Fallback por defecto

    // MÓDULO 4: Instancia global del procesador de señales biométricas
    private val biometricFilter = BiometricFilterActivity()
    private lateinit var overlayUiEngine: OverlayUiEngine
    private lateinit var healthWatchdog: HealthWatchdog // 👈 Nueva instancia
    private lateinit var emergencyDispatcher: EmergencyDispatcher // 👈 Módulo 7
    private lateinit var lifelineTimer: LifelineTimer // 👈 Módulo 8
    private lateinit var dashboardChartManager: DashboardChartManager // 👈 Módulo 9
    private lateinit var gpsLocationProvider: GpsLocationProvider // 👈 Módulo 10


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_monitoring)

        // Recuperar credenciales e información del flujo de Onboarding
        tokenSesion = intent.getStringExtra("TOKEN_SESION") ?: ""
        pacienteId = intent.getIntExtra("PACIENTE_ID", -1)
        telefonoEmergencia = intent.getStringExtra("TELEFONO_EMERGENCIA") ?: "4771234567"

        // Solicitar permisos críticos (SMS y Ubicación/Scanner)
        verificarPermisosBase()

        // Inicializar vistas
        tvBPM = findViewById(R.id.tvBPM)
        tvFingerStatus = findViewById(R.id.tvFingerStatus)
        tvGiroscopio = findViewById(R.id.tvGiroscopio)
        btnAlternarMotor = findViewById(R.id.btnAlternarMotor)
        btnControlBluetooth = findViewById(R.id.btnControlBluetooth)
        listviewDispositivos = findViewById(R.id.listviewDispositivos)
        btnEmergencia = findViewById(R.id.btnEmergencia)

        healthWatchdog = HealthWatchdog(this)
        overlayUiEngine = OverlayUiEngine(this, this) // 👈 Inicializar pasándose a sí mismo como puente
        emergencyDispatcher = EmergencyDispatcher(this) // 👈 Inicialización

        // 👇 Inicializar Módulo 8. El bloque interno se ejecutará en cada "Tick" (cada segundo que baje)
        lifelineTimer = LifelineTimer(emergencyDispatcher) { segundosRestantes ->
            runOnUiThread {
                overlayUiEngine.actualizarSegunderoview(segundosRestantes)
            }
        }

        // Pon esto en tu método onCreate() abajo de tus inicializaciones visuales
        val realTimeChart = findViewById<com.github.mikephil.charting.charts.LineChart>(R.id.realTimeHeartChart)
        dashboardChartManager = DashboardChartManager(realTimeChart)

// Solicita el permiso especial al arrancar la pantalla si hace falta
        overlayUiEngine.verificarYPrepararPermiso()

        adapterLista = ArrayAdapter(this, android.R.layout.simple_list_item_1, listaNombresMostrar)
        listviewDispositivos.adapter = adapterLista


        // CONTROL BOTÓN ESCANEO / DESCONEXIÓN BLE
        /*
        btnControlBluetooth.setOnClickListener {
            if (!estaConectadoBLE) {
                if (validarPermisosBluetooth()) {
                    listaDispositivosRaw.clear()
                    listaNombresMostrar.clear()
                    adapterLista.notifyDataSetChanged()

                    try {
                        bleGattManager.iniciarEscaneo()
                        btnControlBluetooth.text = "ESCANEANDO BRAZALETE..."
                        btnControlBluetooth.setBackgroundTintList(ColorStateList.valueOf(0xFFFFB703.toInt()))
                    } catch (e: Exception) { e.printStackTrace() }
                }
            } else {
                desconectarDispositivoActivo()
            }
        }

         */

        // ESTO ES PARA HACER LA CONECXION DE BLUETHOODT
        /*
        // SELECCIÓN Y VINCULACIÓN MANUAL DESDE LISTA
        listviewDispositivos.setOnItemClickListener { _, _, position, _ ->
            val dispositivoSeleccionado = listaDispositivosRaw[position]

            if (::bleGattManager.isInitialized) {
                bleGattManager.conectarManualmente(dispositivoSeleccionado)

                estaConectadoBLE = true
                btnControlBluetooth.text = "CONECTADO: ${dispositivoSeleccionado.name ?: "Brazalete"}"
                btnControlBluetooth.setBackgroundTintList(ColorStateList.valueOf(0xFFE63946.toInt()))

                listaNombresMostrar.clear()
                listaNombresMostrar.add("Transmisor activo -> ${dispositivoSeleccionado.address}")
                adapterLista.notifyDataSetChanged()
            }
        }

         */

        //NUEVO PARA HACER PRUEBAS

        // 1. En lugar de crear un new BluetoothLEGatt(this, this), recuperamos el que ya está conectado:
        val gattInstancia = ConnectActivity.bleGattCompartido

        if (gattInstancia != null) {
            this.bleGattManager = gattInstancia

            // Le decimos al manager que ahora esta Activity va a escuchar los hilos del MPU6050 y MAX30102
            this.bleGattManager.actualizarCallback(object : BleCallback {
                override fun agregarDispositivoALista(device: BluetoothDevice) {}

                override fun marcarDispositivoDesconectado() {
                    this@MonitoringActivity.marcarDispositivoDesconectado()
                }

                override fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String) {
                    this@MonitoringActivity.recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth)
                }
            })

            // Marcamos la bandera interna como activa para que tu Watchdog empiece a trabajar
            estaConectadoBLE = true
        } else {
            Toast.makeText(this, "Error: No se detectó un brazalete vinculado", Toast.LENGTH_LONG).show()
            finish()
        }

        btnAlternarMotor.setOnClickListener {
            val nuevoEstado = if (motorEncendido == 0) 1 else 0
            enviarOrdenAlRelojPorBluetooth("{\"motor\":$nuevoEstado}")
            actualizarInterfazMotor(nuevoEstado)
        }

        btnEmergencia.setOnClickListener {
            enviarSMS()
        }

        // Al final de tu onCreate()
        gpsLocationProvider = GpsLocationProvider(this)

// Solicitar permisos de GPS al usuario de forma elegante si no los tiene
        // Modifica el bloque de permisos de tu onCreate para que pida también el SMS:
        if (androidx.core.app.ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
            != android.content.pm.PackageManager.PERMISSION_GRANTED ||
            androidx.core.app.ActivityCompat.checkSelfPermission(this, android.Manifest.permission.SEND_SMS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {

            androidx.core.app.ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    android.Manifest.permission.SEND_SMS
                ),
                1001
            )
        }
    }

    /**
     * MÓDULO MÓVIL 3, 4 & 5: Interceptor central de ráfagas BLE
     * Procesa, purifica mediante software y distribuye la telemetría médica.
     */
    fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String) {
        var jsonAjustado = jsonFromBluetooth.trim()
        if (jsonAjustado.startsWith("{") && !jsonAjustado.endsWith("}")) {
            jsonAjustado = "$jsonAjustado}}"
        }

        try {
            val jsonLocal = JSONObject(jsonAjustado)

            // 1. Extracción de Telemetría de Movimiento Cruda (MPU6050)
            val mpu = if (jsonLocal.has("mpu")) jsonLocal.getJSONObject("mpu") else null
            val axCrudo = mpu?.getHardcoreDouble("ax") ?: 0.0
            val ayCrudo = mpu?.getHardcoreDouble("ay") ?: 0.0
            val azCrudo = mpu?.getHardcoreDouble("az") ?: 0.0

            // 2. Extracción de Frecuencia Cardíaca Cruda (MAX30102)
            val maxSensor = if (jsonLocal.has("max30102")) jsonLocal.getJSONObject("max30102") else null
            val bpmCrudo = maxSensor?.optInt("bpm") ?: 0
            val fingerReal = maxSensor?.optBoolean("finger") ?: false

            // =============================================================
            // 🛠️ ENLACE CON EL MÓDULO 4: FILTRADO BIOMÉTRICO EN TIEMPO REAL
            // =============================================================
            val bpmFiltrado = biometricFilter.filtrarBPM(bpmCrudo, fingerReal)
            val (axFiltrado, ayFiltrado, azFiltrado) = biometricFilter.suavizarAcelerometro(axCrudo, ayCrudo, azCrudo)
            // =============================================================

            // RENDERIZADO EN PANTALLA EN TIEMPO REAL (Usando señales estables)
            runOnUiThread {
                tvGiroscopio.text = String.format("X: %.2f | Y: %.2f | Z: %.2f", axFiltrado, ayFiltrado, azFiltrado)

                if (bpmFiltrado != -1) {
                    tvBPM.text = "$bpmFiltrado BPM"
                    tvFingerStatus.text = "Lectura activa (Dedo detectado)"
                    tvFingerStatus.setTextColor(Color.parseColor("#2A9D8F"))

                    // =============================================================
                    // 📊 INTERACCIÓN MÓDULO 9: RENDERIZADO FLUIDO EN EL DASHBOARD
                    // =============================================================
                    dashboardChartManager.añadirMuestraPulso(bpmFiltrado)

                    // MÓDULO 5 (Watchdog Visual): Ajuste cromático según criticidad
                    when {
                        bpmFiltrado > 100 -> tvBPM.setTextColor(Color.parseColor("#E63946"))
                        bpmFiltrado < 60 -> tvBPM.setTextColor(Color.parseColor("#F1A704"))
                        else -> tvBPM.setTextColor(Color.parseColor("#FFFFFF"))
                    }
                } else {
                    // Estado de mitigación de ruido o sensor liberado
                    tvFingerStatus.text = "Ajustando brazalete o filtrando ruido..."
                    tvFingerStatus.setTextColor(Color.parseColor("#6C757D"))
                    tvBPM.setTextColor(Color.parseColor("#6C757D"))
                }
            }

            // =============================================================
            // 🧠 ENLACE CON EL MÓDULO 5: ANALIZADOR DE CRISIS (WATCHDOG INTELIGENTE)
            // =============================================================
            // Nota: Esto corre en segundo plano para no congelar la app
            if (bpmFiltrado != -1) {
                // PERSISTENCIA (Hacia .NET)
                despacharRegistroA_DotNet(bpmFiltrado, axFiltrado, ayFiltrado, azFiltrado)

                // El Watchdog analiza con su IA/Reglas locales si hay riesgo real
                val requiereIntervencion = healthWatchdog.analizarEstadoPaciente(bpmFiltrado, axFiltrado, ayFiltrado, azFiltrado)

                if (requiereIntervencion) {
                    if (motorEncendido == 0) {
                        enviarOrdenAlRelojPorBluetooth("{\"motor\":1}")
                        runOnUiThread { actualizarInterfazMotor(1) }
                        ejecutarVibracionLocalCelular()

                        // =============================================================
                        // 🚨 GATILLO DEL MÓDULO 6: DESPLIEGUE EMERGENTE DE ALTA PRIORIDAD
                        // =============================================================
                        runOnUiThread {
                            overlayUiEngine.desplegarAlertaEmergencia(bpmFiltrado)
                        }

                        // =============================================================
                        // ⏱️ GATILLO DEL MÓDULO 8: INICIAR CUENTA REGRESIVA DE 30 SEGUNDOS
                        // =============================================================
                        lifelineTimer.iniciarCuentaRegresiva(
                            pacienteId,
                            tokenSesion,
                            telefonoEmergencia,
                            bpmFiltrado
                        )
                    }
                } else {
                    // Si el paciente vuelve a rangos estables de forma natural y el cronómetro no corría
                    if (motorEncendido == 1 && !lifelineTimer.IsCorriendo()) {
                        enviarOrdenAlRelojPorBluetooth("{\"motor\":0}")
                        runOnUiThread { actualizarInterfazMotor(0) }
                    }
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error en el procesamiento y enlace de los Módulos del ecosistema: ${e.message}")
        }
    }
    /**
     * MÓDULO MÓVIL 5: Health Watchdog
     * Ejecuta contramedidas de alerta físicas e inalámbricas si los BPM salen de zona segura.
     */
    private fun evaluarWatchdogSalud(bpm: Int) {
        if (bpm > 115 || bpm < 55) {
            if (motorEncendido == 0) {
                enviarOrdenAlRelojPorBluetooth("{\"motor\":1}")
                runOnUiThread { actualizarInterfazMotor(1) }
                ejecutarVibracionLocalCelular()
            }
        } else {
            if (motorEncendido == 1) {
                enviarOrdenAlRelojPorBluetooth("{\"motor\":0}")
                runOnUiThread { actualizarInterfazMotor(0) }
            }
        }
    }

    /**
     * PERSISTENCIA DE DATOS: Envío transaccional seguro a la API REST de .NET
     */
    private fun despacharRegistroA_DotNet(bpm: Int, x: Double, y: Double, z: Double) {
        if (pacienteId == -1 || tokenSesion.isEmpty()) return

        try {
            val jsonBody = JSONObject().apply {
                put("pacienteId", pacienteId)
                put("frecuenciaCardiaca", bpm)
                put("ejeX", x)
                put("ejeY", y)
                put("ejeZ", z)
                put("fechaRegistro", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date()))
            }

            val mediaType = MediaType.parse("application/json; charset=utf-8")
            val body = RequestBody.create(mediaType, jsonBody.toString())
            val tokenFormateado = if (tokenSesion.startsWith("Bearer ")) tokenSesion else "Bearer $tokenSesion"

            val request = Request.Builder()
                .url("$NET_API_URL/RegistrarLectura")
                .header("Authorization", tokenFormateado)
                .post(body)
                .build()

            httpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e(TAG, "Fallo al reportar telemetría a .NET: ${e.message}")
                }
                override fun onResponse(call: Call, response: Response) {
                    response.close()
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error de parseo HTTP: ${e.message}")
        }
    }

    private fun actualizarInterfazMotor(estado: Int) {
        motorEncendido = estado
        if (estado == 1) {
            btnAlternarMotor.text = "APAGAR VIBRADOR"
            btnAlternarMotor.setBackgroundColor(Color.parseColor("#E63946"))
        } else {
            btnAlternarMotor.text = "SISTEMA VINCULADO - BIOMETRÍA OK"
            btnAlternarMotor.setBackgroundColor(Color.parseColor("#2A9D8F"))
        }
    }

    private fun enviarOrdenAlRelojPorBluetooth(jsonComando: String) {
        try {
            if (::bleGattManager.isInitialized) {
                val service = bleGattManager.obtenerGattActivo()?.getService(UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E"))
                val charRX = service?.getCharacteristic(UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E"))

                if (charRX != null) {
                    charRX.value = jsonComando.toByteArray()
                    bleGattManager.obtenerGattActivo()?.writeCharacteristic(charRX)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error transmitiendo comando RX BLE: ${e.message}")
        }
    }

    fun agregarDispositivoALista(device: BluetoothDevice) {
        if (!listaDispositivosRaw.contains(device)) {
            listaDispositivosRaw.add(device)
            listaNombresMostrar.add("${device.name ?: "Brazalete VitalBand"} [${device.address}]")
            adapterLista.notifyDataSetChanged()
        }
    }

    fun marcarDispositivoDesconectado() {
        runOnUiThread {
            estaConectadoBLE = false
            btnControlBluetooth.text = "BUSCAR DISPOSITIVOS BLE"
            btnControlBluetooth.setBackgroundTintList(ColorStateList.valueOf(0xFF0077B6.toInt()))
            listaNombresMostrar.clear()
            listaDispositivosRaw.clear()
            adapterLista.notifyDataSetChanged()

            // Vaciar el buffer histórico del filtro al romper conexión
            biometricFilter.limpiarFiltros()
        }
    }

    private fun desconectarDispositivoActivo() {
        if (::bleGattManager.isInitialized) {
            bleGattManager.desconectarDispositivo()
        }
        marcarDispositivoDesconectado()
    }

    private fun ejecutarVibracionLocalCelular() {
        try {
            val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(300)
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun enviarSMS() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Permiso de SMS denegado", Toast.LENGTH_SHORT).show()
            return
        }

        val mensaje = """
            🚨 ALERTAS VITALBAND
            El paciente requiere asistencia inmediata.
            Último pulso registrado: ${tvBPM.text}
            Monitoreo en tiempo real activo.
        """.trimIndent()

        try {
            val smsManager = this.getSystemService(SmsManager::class.java)
            smsManager?.sendTextMessage(telefonoEmergencia, null, mensaje, null, null)
            Toast.makeText(this, "Alerta SMS enviada al contacto de emergencia", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Fallo al disparar el canal SMS", Toast.LENGTH_SHORT).show()
        }
    }

    private fun verificarPermisosBase() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.SEND_SMS), 100)
        }
    }

    private fun validarPermisosBluetooth(): Boolean {
        val tieneFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val tieneScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true

        if (!tieneFine || !tieneScan) {
            val permisos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            ActivityCompat.requestPermissions(this, permisos, 1)
            return false
        }
        return true
    }

    private fun JSONObject.getHardcoreDouble(key: String): Double {
        return try { this.getDouble(key) } catch (e: Exception) { 0.0 }
    }

    override fun onDestroy() {
        super.onDestroy()
        desconectarDispositivoActivo()
    }

    // =============================================================
// 🎛️ CONTROL DE INTERRUPCIÓN: RESPUESTA MANUAL DEL USUARIO (MÓDULO 6 & 8)
// =============================================================
    override fun onCrisisCancelada() {
        Toast.makeText(this, "Crisis cancelada por el usuario. Desactivando alertas.", Toast.LENGTH_SHORT).show()

        // 1. ⏱️ INTERACCIÓN MÓDULO 8: Se aborta la cuenta regresiva de 30 segundos inmediatamente
        if (::lifelineTimer.isInitialized) {
            lifelineTimer.detenerTemporizador()
        }

        // 2. ⌚ CONTRAMEDIDA FÍSICA: Apagamos el motor de vibración del brazalete de inmediato
        enviarOrdenAlRelojPorBluetooth("{\"motor\":0}")
        actualizarInterfazMotor(0)
    }
}