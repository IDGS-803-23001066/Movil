package com.example.vitalband.ConecxionBluethoot

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import com.example.vitalband.R

class OverlayUiEngine(private val context: Context, private val callback: OverlayUiCallback) {

    private var windowManager: WindowManager? = null
    private var vistaEmergente: View? = null
    private var estaDesplegada = false

    fun verificarYPrepararPermiso(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(context)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return false
            }
        }
        return true
    }

    fun desplegarAlertaEmergencia(bpmRegistrado: Int) {
        if (estaDesplegada) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.e("VitalBandOverlay", "Permiso SYSTEM_ALERT_WINDOW denegado.")
            return
        }

        try {
            windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            vistaEmergente = LayoutInflater.from(context).inflate(R.layout.overlay_emergency_alert, null)

            val tipoVentana = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                tipoVentana,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            )

            val tvBpmAlerta = vistaEmergente?.findViewById<TextView>(R.id.tvBpmAlerta)
            val btnCancelarAlerta = vistaEmergente?.findViewById<Button>(R.id.btnCancelarAlerta)

            tvBpmAlerta?.text = "$bpmRegistrado BPM"

            btnCancelarAlerta?.setOnClickListener {
                removerAlertaEmergencia()
                callback.onCrisisCancelada()
            }

            windowManager?.addView(vistaEmergente, params)
            estaDesplegada = true
        } catch (e: Exception) {
            Log.e("VitalBandOverlay", "Error al inyectar vista overlay: ${e.message}")
        }
    }

    fun removerAlertaEmergencia() {
        if (estaDesplegada && vistaEmergente != null) {
            try {
                windowManager?.removeView(vistaEmergente)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            vistaEmergente = null
            estaDesplegada = false
        }
    }

    /**
     * Permite actualizar visualmente el segundero de la cuenta regresiva desde el Módulo 8.
     */
    fun actualizarSegunderoview(segundos: Int) {
        if (estaDesplegada && vistaEmergente != null) {
            val tvContadorSegundos = vistaEmergente?.findViewById<TextView>(R.id.tvContadorSegundos)
            tvContadorSegundos?.text = "Tiempo restante: ${segundos}s"
        }
    }
}