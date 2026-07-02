package com.example.vitalband.ConecxionBluethoot

import android.util.Log
import java.util.LinkedList
import java.util.Queue

/**
 * MÓDULO MÓVIL 4: Filtrado y Procesamiento de Datos Biométricos
 * Clase encargada de estabilizar ráfagas de datos crudos mediante software,
 * mitigando picos erráticos antes de su persistencia o graficación.
 */
class BiometricFilterActivity {

    private val TAG = "VitalBandFilter"

    // CONFIGURACIÓN DEL FILTRO DE MEDIA MÓVIL (Acelerómetro MPU6050)
    // Una ventana de 5 lecturas equilibra suavizado sin generar retraso (lag) visual
    private val TAMANO_VENTANA = 5
    private val ventanaX: Queue<Double> = LinkedList()
    private val ventanaY: Queue<Double> = LinkedList()
    private val ventanaZ: Queue<Double> = LinkedList()

    /**
     * MÓDULO 4 - SECCIÓN PULSO: Filtro de Umbral Clínico Estricto
     * Valida si la lectura de Frecuencia Cardíaca (BPM) es biológicamente real
     * o si es ruido provocado por el movimiento del sensor sobre la piel.
     *
     * @param bpmCrudo Valor entero directo del sensor MAX30102.
     * @param tieneDedo Bandera booleana de hardware que indica contacto firme con la piel.
     * @return El pulso mitigado si es válido, o -1 si se determina que es un falso positivo.
     */
    fun filtrarBPM(bpmCrudo: Int, tieneDedo: Boolean): Int {
        // Validación A: Si el hardware reporta que el dedo no está colocado, la lectura no es confiable.
        if (!tieneDedo) {
            Log.w(TAG, "Filtro BPM: Lectura descartada. Sensor libre o reacomodándose.")
            return -1
        }

        // Validación B: Umbral clínico de seguridad para un paciente en reposo/actividad promedio.
        // Valores menores a 40 o mayores a 220 suelen ser picos erráticos debido a sacudidas.
        if (bpmCrudo < 40 || bpmCrudo > 220) {
            Log.w(TAG, "Filtro BPM: Pico errático mitigado ($bpmCrudo BPM). Fuera de rango seguro.")
            return -1
        }

        // Lectura limpia y purificada
        return bpmCrudo
    }

    /**
     * MÓDULO 4 - SECCIÓN MOVIMIENTO: Filtro de Media Móvil para el Acelerómetro
     * Atenúa las aceleraciones bruscas instantáneas provocadas por el balanceo natural
     * del brazo del usuario, entregando una señal matemática continua y estable.
     *
     * @param ax Aceleración cruda en eje X.
     * @param ay Aceleración cruda en eje Y.
     * @param az Aceleración cruda en eje Z.
     * @return Un objeto Triple conteniendo los tres ejes suavizados en formato Double.
     */
    fun suavizarAcelerometro(ax: Double, ay: Double, az: Double): Triple<Double, Double, Double> {

        // 1. Procesar Eje X
        if (ventanaX.size >= TAMANO_VENTANA) ventanaX.poll() // Remueve el dato más viejo si la ventana se llenó
        ventanaX.add(ax)                                     // Inyecta la lectura entrante
        val promedioX = ventanaX.average()                   // Calcula la media matemática de la ventana

        // 2. Procesar Eje Y
        if (ventanaY.size >= TAMANO_VENTANA) ventanaY.poll()
        ventanaY.add(ay)
        val promedioY = ventanaY.average()

        // 3. Procesar Eje Z
        if (ventanaZ.size >= TAMANO_VENTANA) ventanaZ.poll()
        ventanaZ.add(az)
        val promedioZ = ventanaZ.average()

        // Retorna la señal estabilizada lista para el Dashboard y análisis del Watchdog
        return Triple(promedioX, promedioY, promedioZ)
    }

    /**
     * Restablece los filtros a cero (Útil cuando el Bluetooth se desconecta
     * para no arrastrar promedios antiguos a una nueva sesión).
     */
    fun limpiarFiltros() {
        ventanaX.clear()
        ventanaY.clear()
        ventanaZ.clear()
        Log.d(TAG, "Historial de filtros limpiado correctamente.")
    }
}