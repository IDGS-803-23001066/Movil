package com.example.vitalband.ConecxionBluethoot

import android.bluetooth.BluetoothDevice

interface BleCallback {
    fun agregarDispositivoALista(device: BluetoothDevice)
    fun marcarDispositivoDesconectado()
    fun recibirDatosBluetoothYEnviarAPHP(jsonFromBluetooth: String)
}