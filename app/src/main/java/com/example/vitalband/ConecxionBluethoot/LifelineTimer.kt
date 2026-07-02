package com.example.vitalband.ConecxionBluethoot

import android.os.CountDownTimer
import android.util.Log

/**
 * MÓDULO MÓVIL 8: Gestor de Temporizador de Cuenta Regresiva (Lifeline Timer)
 * Controla de manera estricta la cuenta regresiva visual e interactiva de 30 segundos.
 * Valida con certeza si el paciente está consciente antes de alarmar a la red de apoyo.
 */
class LifelineTimer(
    private val emergencyDispatcher: EmergencyDispatcher,
    private val onTickCallback: (segundosRestantes: Int) -> Unit
) {

    private val TAG = "VitalBandTimer"
    private var countDownTimer: CountDownTimer? = null
    private var estaCorriendo = false
    private var bpmAlmacenadoCrisis = 80 // Almacena el pulso que gatilló la alerta

    // Variables transaccionales necesarias para el Módulo 7 si el tiempo expira
    private var pacienteId: Int = -1
    private var tokenSesion: String = ""
    private var telefonoEmergencia: String = ""

    /**
     * MÓDULO 8: Inicia la cuenta regresiva estricta de 30 segundos.
     */
    fun iniciarCuentaRegresiva(
        id: Int,
        token: String,
        telefono: String,
        bpm: Int
    ) {
        if (estaCorriendo) return // Evita duplicar cronómetros

        this.pacienteId = id
        this.tokenSesion = token
        this.telefonoEmergencia = telefono
        this.bpmAlmacenadoCrisis = bpm
        this.estaCorriendo = true

        Log.w(TAG, "⏱️ Lifeline Timer: Iniciando conteo regresivo de 30 segundos de prueba de vida.")

        // 30000 milisegundos = 30 segundos, bajando en intervalos de 1 segundo (1000 ms)
        countDownTimer = object : CountDownTimer(30000, 1000) {

            override fun onTick(millisUntilFinished: Long) {
                val segundosRestantes = (millisUntilFinished / 1000).toInt()
                // Notifica a la Activity mediante el callback para actualizar la interfaz del Módulo 6
                onTickCallback(segundosRestantes)
            }

            override fun onFinish() {
                estaCorriendo = false
                Log.e(TAG, "🚨 ¡TIEMPO EXPIRADO! El usuario no respondió. Confirmada la pérdida de consciencia.")

                // INTERACCIÓN Y CONTRIBUCIÓN: Dispara de forma autónoma el Módulo Móvil 7
                // Nota: Por ahora pasamos null en ubicación, en el siguiente módulo acoplamos el GPS Provider
                emergencyDispatcher.dispararProtocoloSOS(
                    pacienteId,
                    tokenSesion,
                    telefonoEmergencia,
                    bpmAlmacenadoCrisis,
                    null
                )
            }
        }.start()
    }

    /**
     * MÓDULO 8: Detiene de golpe el reloj si el usuario presiona "Estoy Bien" en el Módulo 6.
     */
    fun detenerTemporizador() {
        if (estaCorriendo) {
            countDownTimer?.cancel()
            countDownTimer = null
            estaCorriendo = false
            Log.d(TAG, "✅ Lifeline Timer: Temporizador abortado de forma segura por el usuario.")
        }
    }

    fun IsCorriendo(): Boolean = estaCorriendo
}