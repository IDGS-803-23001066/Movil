package com.example.vitalband.ConecxionBluethoot

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.UUID

@SuppressLint("MissingPermission")
class BluetoothLEGatt(
    private val context: Context,
    private var bleCallback: BleCallback // 👈 Cambiado con éxito
) {

    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
    private var bluetoothGatt: BluetoothGatt? = null

    // 🚀 NUEVO: Herramienta para asegurar que los hilos del ESP32 toquen la interfaz de forma segura
    private val mainHandler = Handler(Looper.getMainLooper())

    // UUIDs exactos del ESP32
    private val SERVICE_UUID =
        UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")

    private val CHARACTERISTIC_UUID_TX =
        UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")

    private val DESCRIPTOR_UUID =
        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /**
     * Cambiar en caliente quién recibe los datos (Conexión o Monitoreo)
     */
    fun actualizarCallback(nuevoCallback: BleCallback) {
        this.bleCallback = nuevoCallback
    }

    /**
     * Iniciar escaneo BLE
     */
    fun iniciarEscaneo() {
        println("VitalBand BLE: Iniciando escaneo...")
        bluetoothLeScanner?.startScan(leScanCallback)
    }

    /**
     * Escucha dispositivos BLE encontrados
     */
    private val leScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (device != null && !device.name.isNullOrEmpty()) {
                // 🛠️ CORREGIDO: Ahora usa mainHandler y bleCallback dinámico
                mainHandler.post {
                    bleCallback.agregarDispositivoALista(device)
                }
            }
        }
    }

    /**
     * Conexión manual desde ListView
     */
    fun conectarManualmente(device: BluetoothDevice) {
        println("VitalBand BLE: Conectando a -> ${device.name} [${device.address}]")
        bluetoothLeScanner?.stopScan(leScanCallback)
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
    }

    /**
     * Desconectar BLE
     */
    fun desconectarDispositivo() {
        try {
            bluetoothGatt?.let { gatt ->
                gatt.disconnect()
                gatt.close()
                bluetoothGatt = null
                println("VitalBand BLE: Conexión cerrada correctamente.")
            }
        } catch (e: Exception) {
            println("Error al desconectar: ${e.message}")
        }
    }

    /**
     * Compartir GATT activo
     */
    fun obtenerGattActivo(): BluetoothGatt? {
        return bluetoothGatt
    }

    /**
     * Callbacks BLE
     */
    private val gattCallback = object : BluetoothGattCallback() {

        private val acumuladorMensaje = StringBuilder()

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                println("VitalBand BLE: Conectado. Solicitando MTU...")
                acumuladorMensaje.setLength(0)
                gatt.requestMtu(512)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                println("VitalBand BLE: Dispositivo desconectado.")
                acumuladorMensaje.setLength(0)

                // 🛠️ CORREGIDO: Avisa de forma segura que se rompió la conexión
                mainHandler.post {
                    bleCallback.marcarDispositivoDesconectado()
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            println("VitalBand BLE: MTU actualizado a $mtu")
            gatt?.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val service = gatt.getService(SERVICE_UUID)
                val characteristicTX = service?.getCharacteristic(CHARACTERISTIC_UUID_TX)

                if (characteristicTX != null) {
                    gatt.setCharacteristicNotification(characteristicTX, true)
                    val descriptor = characteristicTX.getDescriptor(DESCRIPTOR_UUID)
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    gatt.writeDescriptor(descriptor)
                    println("VitalBand BLE: Notificaciones activadas.")
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == CHARACTERISTIC_UUID_TX) {
                val fragmentoRaw = String(characteristic.value)

                if (fragmentoRaw.startsWith("{")) {
                    acumuladorMensaje.setLength(0)
                }

                acumuladorMensaje.append(fragmentoRaw)
                val mensajeCompleto = acumuladorMensaje.toString()

                if (mensajeCompleto.startsWith("{") && mensajeCompleto.endsWith("}")) {
                    // 🛠️ CORREGIDO: Envía el JSON completo a la pantalla que esté activa mediante el Handler
                    mainHandler.post {
                        bleCallback.recibirDatosBluetoothYEnviarAPHP(mensajeCompleto)
                    }
                    acumuladorMensaje.setLength(0)
                }
            }
        }
    }
}