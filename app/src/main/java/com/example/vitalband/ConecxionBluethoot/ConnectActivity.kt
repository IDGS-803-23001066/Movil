package com.example.vitalband.ConecxionBluethoot

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.bluetooth.BluetoothDevice
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.vitalband.R

class ConnectActivity : AppCompatActivity() {

    private lateinit var btnControlBluetooth: Button
    private lateinit var listviewDispositivos: ListView
    private lateinit var progressCargando: ProgressBar

    private val listaDispositivosRaw = ArrayList<BluetoothDevice>()
    private val listaNombresMostrar = ArrayList<String>()
    private lateinit var adapterLista: ArrayAdapter<String>

    companion object {
        var bleGattCompartido: BluetoothLEGatt? = null
        private const val CODIGO_PERMISOS_BT = 101 // Código identificador único
    }

    private var estaConectadoBLE = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connect)

        btnControlBluetooth = findViewById(R.id.btnControlBluetooth)
        listviewDispositivos = findViewById(R.id.listviewDispositivos)
        progressCargando = findViewById(R.id.progressCargando)

        adapterLista = ArrayAdapter(this, android.R.layout.simple_list_item_1, listaNombresMostrar)
        listviewDispositivos.adapter = adapterLista

        bleGattCompartido = BluetoothLEGatt(this, object : BleCallback {
            override fun agregarDispositivoALista(device: BluetoothDevice) {
                // Validación para evitar que arroje error si el dispositivo no tiene nombre aún en el escaneo
                val permissionScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ContextCompat.checkSelfPermission(this@ConnectActivity, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                } else true

                if (permissionScan) {
                    if (!listaDispositivosRaw.contains(device)) {
                        listaDispositivosRaw.add(device)
                        listaNombresMostrar.add("${device.name ?: "Brazalete VitalBand"} [${device.address}]")
                        adapterLista.notifyDataSetChanged()
                    }
                }
            }

            override fun marcarDispositivoDesconectado() {
                runOnUiThread {
                    estaConectadoBLE = false
                    progressCargando.visibility = View.GONE
                    btnControlBluetooth.text = "BUSCAR DISPOSITIVOS BLE"
                    btnControlBluetooth.setBackgroundTintList(ColorStateList.valueOf(0xFF0077B6.toInt()))
                    listaNombresMostrar.clear()
                    listaDispositivosRaw.clear()
                    adapterLista.notifyDataSetChanged()
                }
            }

            override fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String) {}
        })

        btnControlBluetooth.setOnClickListener {
            if (!estaConectadoBLE) {
                if (validarPermisosBluetooth()) {
                    ejecutarEscaneoSeguro()
                }
            } else {
                bleGattCompartido?.desconectarDispositivo()
                progressCargando.visibility = View.GONE
            }
        }

        listviewDispositivos.setOnItemClickListener { _, _, position, _ ->
            val dispositivoSeleccionado = listaDispositivosRaw[position]
            Toast.makeText(this, "Vinculando hardware...", Toast.LENGTH_SHORT).show()

            progressCargando.visibility = View.GONE
            bleGattCompartido?.conectarManualmente(dispositivoSeleccionado)

            val intent = Intent(this, MonitoringActivity::class.java).apply {
                putExtra("TOKEN_SESION", intent.getStringExtra("TOKEN_SESION"))
                putExtra("PACIENTE_ID", intent.getIntExtra("PACIENTE_ID", -1))
                putExtra("TELEFONO_EMERGENCIA", intent.getStringExtra("TELEFONO_EMERGENCIA"))
            }
            startActivity(intent)
            finish()
        }
    }

    // Encapsulamos la lógica del escaneo para poder llamarla desde el botón o desde la respuesta de permisos
    private fun ejecutarEscaneoSeguro() {
        listaDispositivosRaw.clear()
        listaNombresMostrar.clear()
        adapterLista.notifyDataSetChanged()
        try {
            bleGattCompartido?.iniciarEscaneo()
            progressCargando.visibility = View.VISIBLE
            btnControlBluetooth.text = "ESCANEANDO BRAZALETE..."
            btnControlBluetooth.setBackgroundTintList(ColorStateList.valueOf(0xFFFFB703.toInt()))
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error al iniciar escaneo: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun validarPermisosBluetooth(): Boolean {
        val tieneFine = ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        val tieneScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true

        if (!tieneFine || !tieneScan) {
            // 1. CREAMOS E INICIALIZAMOS LA VARIABLE CORRECTAMENTE
            val permisos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.BLUETOOTH_SCAN,
                    android.Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }

            // 2. CORREGIMOS EL LLAMADO A LA FUNCIÓN (Lleva 3 parámetros obligatorios)
            // Parámetro 1: La actividad actual (this)
            // Parámetro 2: El arreglo de textos con los permisos (permisos)
            // Parámetro 3: El código entero identificador (CODIGO_PERMISOS_BT)
            ActivityCompat.requestPermissions(this, permisos, CODIGO_PERMISOS_BT)

            return false
        }
        return true
    }

    // 🚀 NUEVO MÉTODO: Escucha si el usuario le dio a "Permitir" en la ventanita de Android
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CODIGO_PERMISOS_BT) {
            var todosAceptados = true
            for (resultado in grantResults) {
                if (resultado != PackageManager.PERMISSION_GRANTED) {
                    todosAceptados = false
                    break
                }
            }

            if (todosAceptados) {
                // Si aceptó los permisos, inicia el escaneo automáticamente sin que vuelva a pulsar el botón
                ejecutarEscaneoSeguro()
            } else {
                Toast.makeText(this, "Se requieren permisos de ubicación y Bluetooth para detectar el reloj", Toast.LENGTH_LONG).show()
            }
        }
    }
}