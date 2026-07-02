package com.example.vitalband.ConecxionBluethoot

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * MÓDULO MÓVIL 7: Despachador Automático de Protocolo SOS (Emergency Dispatcher)
 * Se activa de forma autónoma cuando expira la ventana de tiempo del Módulo 8 o por pánico manual.
 * Controla las telecomunicaciones concurrentes (SMS Local + Transmisión Nube Web .NET).
 */
class EmergencyDispatcher(private val context: Context) {

    private val TAG = "VitalBandDispatcher"
    private val httpClient = OkHttpClient()

    // Inyección de dependencias nativa del Módulo 10
    private val gpsProvider = GpsLocationProvider(context)

    // Tu URL oficial de producción en Azure
    private val NET_API_URL = "https://tu-api-dotnet.azurewebsites.net/api/Biometric/RegistrarCrisisSOS"

    /**
     * MÓDULO 7: Orquesta el protocolo de emergencia total interactuando de forma asíncrona
     * con el hardware del Módulo 10 (GPS Location Provider) para obtener coordenadas vigentes.
     */
    fun dispararProtocoloSOS(
        pacienteId: Int,
        tokenSesion: String,
        telefonoEmergencia: String,
        bpmCrisis: Int,
        onFlujoCompletado: (() -> Unit)? = null
    ) {
        Log.e(TAG, "🚨 ¡INICIANDO PROTOCOLO SOS AUTOMÁTICO! Confirmada la situación de desamparo.")

        // 1. INTERACCIÓN MÓDULO 10: Consultamos al GPS antes de despachar los canales de alerta
        gpsProvider.obtenerCoordenadasDeRescate { urlMaps ->

            // Extraer coordenadas aproximadas a partir de la URL generada por el proveedor para la Nube
            // Si la URL contiene datos válidos, se envían; si no, se mandan en 0.0 para evitar crashes
            var latitud = 0.0
            var longitud = 0.0

            if (urlMaps.contains(",") && urlMaps.contains("maps.google.com")) {
                try {
                    val coordenadas = urlMaps.substringAfterLast("/").split(",")
                    latitud = coordenadas[0].toDouble()
                    longitud = coordenadas[1].toDouble()
                } catch (e: Exception) {
                    Log.e(TAG, "No se pudieron parsear las coordenadas exactas para el JSON: ${e.message}")
                }
            }

            // 2. CANAL 1: Construir la Ficha Médica de Rescate para el SMS Clínico
            val mensajeSMS = """
                🚨 VITALBAND: ALERTA SOS AUTOMÁTICA
                El paciente con ID: $pacienteId requiere asistencia urgente.
                Último pulso crítico: $bpmCrisis BPM.
                Ubicación actual: $urlMaps
                Se requiere ambulancia o asistencia médica inmediata.
            """.trimIndent()

            // Despachar SMS de forma directa y autónoma
            inyectarSmsDeRescate(telefonoEmergencia, mensajeSMS)

            // 3. CANAL 2: Reportar en tiempo real al Módulo Web 1 (.NET Backend en Azure)
            subirAlertaCrisisANube(pacienteId, tokenSesion, bpmCrisis, latitud, longitud)

            // Ejecutar el Callback de cierre de interfaz de usuario si existe
            onFlujoCompletado?.invoke()
        }
    }

    /**
     * Controla el hardware celular para inyectar el SMS clínico directo sin intervención de apps externas.
     */
    private fun inyectarSmsDeRescate(telefono: String, mensaje: String) {
        if (telefono.isEmpty()) {
            Log.e(TAG, "❌ SMS cancelado: No se configuró ningún número de emergencia asignado.")
            return
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "❌ No se puede enviar SMS. Permisos denegados por el sistema operativo.")
            return
        }

        try {
            val smsManager = context.getSystemService(SmsManager::class.java)
            smsManager?.sendTextMessage(telefono, null, mensaje, null, null)
            Log.i(TAG, "📲 [SMS DESPACHADO] Alertas enviadas con éxito al número: $telefono")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error fatal al despachar el SMS físico: ${e.message}")
        }
    }

    /**
     * Sube el reporte de la crisis en tiempo real para que aparezca en el panel del Doctor (Módulo Web 1).
     */
    private fun subirAlertaCrisisANube(pacienteId: Int, tokenSesion: String, bpm: Int, lat: Double, lon: Double) {
        if (pacienteId == -1 || tokenSesion.isEmpty()) return

        try {
            // Se mantiene tu formato de fecha exacto requerido por el Model Bind de C#
            val fechaFormateada = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(Date())

            val jsonBody = JSONObject().apply {
                put("pacienteId", pacienteId)
                put("frecuenciaCardiacaCrisis", bpm)
                put("latitud", lat)
                put("longitud", lon)
                put("fechaAlerta", fechaFormateada)
            }

            val mediaType = MediaType.parse("application/json; charset=utf-8")
            // Usamos tu sintaxis base de RequestBody
            val body = RequestBody.create(mediaType, jsonBody.toString())
            val tokenFormateado = if (tokenSesion.startsWith("Bearer ")) tokenSesion else "Bearer $tokenSesion"

            val request = Request.Builder()
                .url(NET_API_URL)
                .header("Authorization", tokenFormateado)
                .post(body)
                .build()

            httpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e(TAG, "❌ [HTTP FAIL] Error de red al reportar SOS a .NET: ${e.message}")
                }
                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        if (response.isSuccessful) {
                            Log.i(TAG, "🌐 [HTTP OK] Módulo Web 1 (.NET en Azure) notificado. Código: ${response.code()}")
                        } else {
                            Log.e(TAG, "⚠️ [HTTP ERROR] El servidor web rechazó la alerta SOS. Código: ${response.code()}")
                        }
                    }
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error parseando JSON de crisis: ${e.message}")
        }
    }
}