package com.example.vitalband.ConecxionBluethoot

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.telephony.SmsManager
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.vitalband.R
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
class MonitoringFragment : Fragment(), OverlayUiCallback {

    private val TAG = "VitalBandMonitor"
    private val httpClient = OkHttpClient()
    private val NET_API_URL = "https://tu-api-dotnet.azurewebsites.net/api/Biometric"

    private lateinit var tvBPM: TextView
    private lateinit var tvFingerStatus: TextView
    private lateinit var tvGiroscopio: TextView
    private lateinit var btnAlternarMotor: Button
    private lateinit var btnEmergencia: Button

    // ✂️ Se eliminaron las variables visuales del ListView y el botón de escaneo duplicados

    private lateinit var bleGattManager: BluetoothLEGatt
    private var motorEncendido = 0
    private var estaConectadoBLE = false

    private var tokenSesion: String = ""
    private var pacienteId: Int = -1
    private var telefonoEmergencia: String = "4771234567"

    private val biometricFilter = BiometricFilterActivity()
    private lateinit var overlayUiEngine: OverlayUiEngine
    private lateinit var healthWatchdog: HealthWatchdog
    private lateinit var emergencyDispatcher: EmergencyDispatcher
    private lateinit var lifelineTimer: LifelineTimer
    private lateinit var dashboardChartManager: DashboardChartManager
    private lateinit var gpsLocationProvider: GpsLocationProvider

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_monitoring, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ctx = requireContext()
        val act = requireActivity()

        // Persistencia y recuperación de sesión unificada desde .NET
        val prefs = act.getSharedPreferences("auth_session", Context.MODE_PRIVATE)
        tokenSesion = prefs.getString("token_sesion", "") ?: ""
        pacienteId = prefs.getInt("perfil_id", -1)
        telefonoEmergencia = prefs.getString("TELEFONO_EMERGENCIA", "4771234567") ?: "4771234567"

        if (tokenSesion.isEmpty()) tokenSesion = arguments?.getString("TOKEN_SESION") ?: ""
        if (pacienteId == -1) pacienteId = arguments?.getInt("PACIENTE_ID") ?: -1

        verificarPermisosBase()

        // Vincular componentes estrictamente presentes en tu nuevo fragment_monitoring.xml
        tvBPM = view.findViewById(R.id.tvBPM)
        tvFingerStatus = view.findViewById(R.id.tvFingerStatus)
        tvGiroscopio = view.findViewById(R.id.tvGiroscopio)
        btnAlternarMotor = view.findViewById(R.id.btnAlternarMotor)
        btnEmergencia = view.findViewById(R.id.btnEmergencia)

        healthWatchdog = HealthWatchdog(ctx)
        overlayUiEngine = OverlayUiEngine(ctx, this)
        emergencyDispatcher = EmergencyDispatcher(ctx)

        lifelineTimer = LifelineTimer(emergencyDispatcher) { segundosRestantes ->
            activity?.runOnUiThread {
                overlayUiEngine.actualizarSegunderoview(segundosRestantes)
            }
        }

        val realTimeChart = view.findViewById<com.github.mikephil.charting.charts.LineChart>(R.id.realTimeHeartChart)
        dashboardChartManager = DashboardChartManager(realTimeChart)

        overlayUiEngine.verificarYPrepararPermiso()

        // 🔧 Recuperamos la conexión activa realizada previamente en tu ConnectActivity
        val gattInstancia = ConnectActivity.bleGattCompartido

        if (gattInstancia != null) {
            this.bleGattManager = gattInstancia

            // Re-enlazamos los hilos de escucha hacia las funciones de este Fragmento
            this.bleGattManager.actualizarCallback(object : BleCallback {
                override fun agregarDispositivoALista(device: BluetoothDevice) {}

                override fun marcarDispositivoDesconectado() {
                    this@MonitoringFragment.marcarDispositivoDesconectadoPorHardware()
                }

                override fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String) {
                    this@MonitoringFragment.recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth)
                }
            })

            estaConectadoBLE = true
        } else {
            Toast.makeText(ctx, "Aviso: No se detectó un brazalete activo", Toast.LENGTH_LONG).show()
        }

        btnAlternarMotor.setOnClickListener {
            val nuevoEstado = if (motorEncendido == 0) 1 else 0
            enviarOrdenAlRelojPorBluetooth("{\"motor\":$nuevoEstado}")
            actualizarInterfazMotor(nuevoEstado)
        }

        btnEmergencia.setOnClickListener {
            enviarSMS()
        }

        gpsLocationProvider = GpsLocationProvider(ctx)

        if (ActivityCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                act,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.SEND_SMS),
                1001
            )
        }
    }

    fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String) {
        if (context == null || activity == null) return

        var jsonAjustado = jsonFromBluetooth.trim()
        if (jsonAjustado.startsWith("{") && !jsonAjustado.endsWith("}")) {
            jsonAjustado = "$jsonAjustado}}"
        }

        try {
            val jsonLocal = JSONObject(jsonAjustado)
            val mpu = if (jsonLocal.has("mpu")) jsonLocal.getJSONObject("mpu") else null
            val axCrudo = mpu?.getHardcoreDouble("ax") ?: 0.0
            val ayCrudo = mpu?.getHardcoreDouble("ay") ?: 0.0
            val azCrudo = mpu?.getHardcoreDouble("az") ?: 0.0

            val maxSensor = if (jsonLocal.has("max30102")) jsonLocal.getJSONObject("max30102") else null
            val bpmCrudo = maxSensor?.optInt("bpm") ?: 0
            val fingerReal = maxSensor?.optBoolean("finger") ?: false

            val bpmFiltrado = biometricFilter.filtrarBPM(bpmCrudo, fingerReal)
            val (axFiltrado, ayFiltrado, azFiltrado) = biometricFilter.suavizarAcelerometro(axCrudo, ayCrudo, azCrudo)

            activity?.runOnUiThread {
                if (view == null) return@runOnUiThread

                tvGiroscopio.text = String.format("X: %.2f | Y: %.2f | Z: %.2f", axFiltrado, ayFiltrado, azFiltrado)

                if (bpmFiltrado != -1) {
                    tvBPM.text = "$bpmFiltrado BPM"
                    tvFingerStatus.text = "Lectura activa (Dedo detectado)"
                    tvFingerStatus.setTextColor(Color.parseColor("#2A9D8F"))

                    dashboardChartManager.añadirMuestraPulso(bpmFiltrado)

                    when {
                        bpmFiltrado > 100 -> tvBPM.setTextColor(Color.parseColor("#E63946"))
                        bpmFiltrado < 60 -> tvBPM.setTextColor(Color.parseColor("#F1A704"))
                        else -> tvBPM.setTextColor(Color.parseColor("#FFFFFF"))
                    }
                } else {
                    tvFingerStatus.text = "Ajustando brazalete o filtrando ruido..."
                    tvFingerStatus.setTextColor(Color.parseColor("#6C757D"))
                    tvBPM.setTextColor(Color.parseColor("#6C757D"))
                }
            }

            if (bpmFiltrado != -1) {
                despacharRegistroA_DotNet(bpmFiltrado, axFiltrado, ayFiltrado, azFiltrado)
                val requiereIntervencion = healthWatchdog.analizarEstadoPaciente(bpmFiltrado, axFiltrado, ayFiltrado, azCrudo)

                if (requiereIntervencion) {
                    if (motorEncendido == 0) {
                        enviarOrdenAlRelojPorBluetooth("{\"motor\":1}")
                        activity?.runOnUiThread { actualizarInterfazMotor(1) }
                        ejecutarVibracionLocalCelular()

                        activity?.runOnUiThread {
                            overlayUiEngine.desplegarAlertaEmergencia(bpmFiltrado)
                        }

                        lifelineTimer.iniciarCuentaRegresiva(pacienteId, tokenSesion, telefonoEmergencia, bpmFiltrado)
                    }
                } else {
                    if (motorEncendido == 1 && !lifelineTimer.IsCorriendo()) {
                        enviarOrdenAlRelojPorBluetooth("{\"motor\":0}")
                        activity?.runOnUiThread { actualizarInterfazMotor(0) }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en el procesamiento y enlace de los Módulos: ${e.message}")
        }
    }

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
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun actualizarInterfazMotor(estado: Int) {
        motorEncendido = estado
        if (view == null) return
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
        } catch (e: Exception) { Log.e(TAG, "Error transmitiendo comando RX BLE: ${e.message}") }
    }

    fun marcarDispositivoDesconectadoPorHardware() {
        activity?.runOnUiThread {
            if (view == null) return@runOnUiThread
            estaConectadoBLE = false
            biometricFilter.limpiarFiltros()
            Toast.makeText(context, "Brazalete desconectado por hardware", Toast.LENGTH_SHORT).show()
        }
    }

    private fun ejecutarVibracionLocalCelular() {
        val safeContext = context ?: return
        try {
            val vibrator = safeContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION") vibrator.vibrate(300)
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun enviarSMS() {
        val safeContext = context ?: return
        if (ContextCompat.checkSelfPermission(safeContext, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(safeContext, "Permiso de SMS denegado", Toast.LENGTH_SHORT).show()
            return
        }
        val mensaje = "🚨 ALERTAS VITALBAND\nEl paciente requiere asistencia inmediata.\nÚltimo pulso registrado: ${tvBPM.text}"
        try {
            val smsManager = safeContext.getSystemService(SmsManager::class.java)
            smsManager?.sendTextMessage(telefonoEmergencia, null, mensaje, null, null)
            Toast.makeText(safeContext, "Alerta SMS enviada", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun verificarPermisosBase() {
        val safeContext = context ?: return
        if (ContextCompat.checkSelfPermission(safeContext, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(requireActivity(), arrayOf(Manifest.permission.SEND_SMS), 100)
        }
    }

    private fun validarPermisosBluetooth(): Boolean {
        val safeContext = context ?: return false
        val tieneFine = ContextCompat.checkSelfPermission(safeContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val tieneScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(safeContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(safeContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true

        if (!tieneFine || !tieneScan) {
            val permisos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            ActivityCompat.requestPermissions(requireActivity(), permisos, 1)
            return false
        }
        return true
    }

    private fun JSONObject.getHardcoreDouble(key: String): Double = try { this.getDouble(key) } catch (e: Exception) { 0.0 }

    override fun onDestroyView() {
        super.onDestroyView()
    }

    override fun onCrisisCancelada() {
        val safeContext = context ?: return
        Toast.makeText(safeContext, "Crisis cancelada.", Toast.LENGTH_SHORT).show()
        if (::lifelineTimer.isInitialized) { lifelineTimer.detenerTemporizador() }
        enviarOrdenAlRelojPorBluetooth("{\"motor\":0}")
        actualizarInterfazMotor(0)
    }
}