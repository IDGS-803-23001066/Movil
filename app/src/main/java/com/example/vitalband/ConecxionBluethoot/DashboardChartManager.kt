package com.example.vitalband.ConecxionBluethoot

import android.graphics.Color
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet

/**
 * MÓDULO MÓVIL 9: Monitor y Visualización Dinámica de Signos (Real-Time Health Dashboard)
 * Gestiona el renderizado vectorial y fluido de la telemetría cardíaca en tiempo real.
 */
class DashboardChartManager(private val chart: LineChart) {

    private val entradasPulso = ArrayList<Entry>()
    private var contadorTiempo = 0f
    private val MAX_PUNTOS_VISIBLES = 30f

    init {
        configurarEstiloGrafica()
    }

    private fun configurarEstiloGrafica() {
        chart.apply {
            description.isEnabled = false
            setTouchEnabled(false)
            isDragEnabled = false
            isScaleXEnabled = false
            isScaleYEnabled = false
            setPinchZoom(false)
            setBackgroundColor(Color.parseColor("#121214"))
            legend.isEnabled = false
        }

        // Configurar Eje X (Tiempo de muestreo)
        chart.xAxis.apply {
            textColor = Color.WHITE
            position = XAxis.XAxisPosition.BOTTOM
            setDrawGridLines(false)
            // 💡 Se eliminó la línea con error ya que el eje está deshabilitado abajo
            isEnabled = false // Ocultar etiquetas para diseño limpio
        }

        // Configurar Eje Y Izquierdo (BPM)
        chart.axisLeft.apply {
            textColor = Color.parseColor("#E63946")
            axisMaximum = 160f
            axisMinimum = 40f
            setDrawGridLines(true)
            gridColor = Color.parseColor("#2C2C35")
        }

        chart.axisRight.isEnabled = false // Ocultar eje derecho
    }

    /**
     * MÓDULO 9: Inyecta un nuevo punto purificado del Módulo 4 en la gráfica vectorial.
     */
    fun añadirMuestraPulso(bpm: Int) {
        entradasPulso.add(Entry(contadorTiempo, bpm.toFloat()))
        contadorTiempo++

        // Mantener una ventana deslizable para que la gráfica avance fluidamente
        if (entradasPulso.size > MAX_PUNTOS_VISIBLES) {
            entradasPulso.removeAt(0)
        }

        val dataSet = LineDataSet(entradasPulso, "Pulso").apply {
            mode = LineDataSet.Mode.CUBIC_BEZIER // Hace que la línea se vea curva y fluida (vectorial)
            color = Color.parseColor("#E63946") // Rojo VitalBand
            lineWidth = 3f
            setDrawCircles(false) // Quita los círculos en cada punto para mayor fluidez
            setDrawValues(false)  // Quita los números flotantes sobre la línea
            isHighlightEnabled = false
        }

        chart.data = LineData(dataSet)
        chart.notifyDataSetChanged()
        chart.setVisibleXRangeMaximum(MAX_PUNTOS_VISIBLES)
        chart.moveViewToX(contadorTiempo)
    }
}