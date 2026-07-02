package com.example.vitalband.ConecxionBluethoot

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * MÓDULO MÓVIL 10: Proveedor de Servicios Nativos de Localización (GPS Location Provider)
 * Administra la integración nativa con el hardware GPS para calcular la ubicación satelital.
 */
class GpsLocationProvider(private val context: Context) {

    private val TAG = "VitalBandGPS"
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    /**
     * MÓDULO 10: Obtiene la ubicación actual de alta precisión de forma instantánea.
     * Utiliza un Callback (lambda) para retornar el string con el enlace de Google Maps.
     */
    @SuppressLint("MissingPermission") // Los permisos se validan previamente en la Activity
    fun obtenerCoordenadasDeRescate(onUbicacionLista: (urlMaps: String) -> Unit) {
        Log.d(TAG, "📡 GPS Provider: Solicitando coordenadas de alta precisión al hardware...")

        // Forzamos alta precisión para garantizar certeza de ubicación (dentro o fuera del campus)
        val tokenCancelacion = CancellationTokenSource()

        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            tokenCancelacion.token
        ).addOnSuccessListener { location: Location? ->
            if (location != null) {
                val latitud = location.latitude
                val longitud = location.longitude

                // INTERACCIÓN Y CONTRIBUCIÓN: Genera el enlace directo hacia mapas digitales
                val urlGoogleMaps = "https://www.google.com/maps?q=$latitud,$longitud"
                Log.i(TAG, "📍 Coordenadas obtenidas con éxito: $urlGoogleMaps")
                onUbicacionLista(urlGoogleMaps)
            } else {
                // Mitigación por si el GPS está apagado o tardó en responder: usar última ubicación conocida
                fusedLocationClient.lastLocation.addOnSuccessListener { lastKnownLocation: Location? ->
                    if (lastKnownLocation != null) {
                        val urlGoogleMaps = "https://www.google.com/maps?q=${lastKnownLocation.latitude},${lastKnownLocation.longitude}"
                        Log.w(TAG, "📍 GPS fallback: Usando última ubicación conocida: $urlGoogleMaps")
                        onUbicacionLista(urlGoogleMaps)
                    } else {
                        Log.e(TAG, "❌ No se pudo determinar ninguna ubicación GPS.")
                        onUbicacionLista("Ubicación no disponible (GPS Desactivado)")
                    }
                }
            }
        }.addOnFailureListener { e ->
            Log.e(TAG, "❌ Error severo en el hardware GPS: ${e.message}")
            onUbicacionLista("Error al adquirir GPS")
        }
    }
}