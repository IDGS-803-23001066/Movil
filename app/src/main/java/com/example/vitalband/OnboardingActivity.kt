package com.example.vitalband

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import android.content.Intent
import android.content.Context // 🚀 Importante
import com.example.vitalband.Login.LoginActivity

class OnboardingActivity : AppCompatActivity() {

    lateinit var dot1: View
    lateinit var dot2: View
    lateinit var dot3: View

    private var pagina = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 🚀 UNIFICADO: Usamos "auth_session" para centralizar la persistencia
        val prefs = getSharedPreferences("auth_session", Context.MODE_PRIVATE)
        val visto = prefs.getBoolean("onboarding_visto", false)

        if (visto) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_onboarding)

        val txtPaso = findViewById<TextView>(R.id.txtPaso)
        val txtTitulo = findViewById<TextView>(R.id.txtTitulo)
        val txtDescripcion = findViewById<TextView>(R.id.txtDescripcion)
        val img = findViewById<ImageView>(R.id.imgOnboarding)

        val btnSiguiente = findViewById<Button>(R.id.btnSiguiente)
        val btnOmitir = findViewById<Button>(R.id.btnOmitir)

        dot1 = findViewById(R.id.dot1)
        dot2 = findViewById(R.id.dot2)
        dot3 = findViewById(R.id.dot3)

        // 🔥 BOTÓN SIGUIENTE
        btnSiguiente.setOnClickListener {
            if (pagina == 2) {
                guardarOnboardingVisto()
                val intent = Intent(this, LoginActivity::class.java)
                startActivity(intent)
                finish()
            } else {
                pagina++
                actualizarPantalla(pagina, txtPaso, txtTitulo, txtDescripcion, img)
                actualizarDots(pagina)
            }
        }

        // 🔥 BOTÓN OMITIR
        btnOmitir.setOnClickListener {
            guardarOnboardingVisto()
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
        }

        // 🔥 INICIO
        actualizarPantalla(0, txtPaso, txtTitulo, txtDescripcion, img)
        actualizarDots(0)
    }

    // 🚀 UNIFICADO: Guardar en el archivo común "auth_session"
    private fun guardarOnboardingVisto() {
        val prefs = getSharedPreferences("auth_session", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("onboarding_visto", true).apply()
    }

    private fun actualizarPantalla(
        pagina: Int,
        txtPaso: TextView,
        txtTitulo: TextView,
        txtDescripcion: TextView,
        img: ImageView
    ) {
        val btnSiguiente = findViewById<Button>(R.id.btnSiguiente)

        when (pagina) {
            0 -> {
                txtPaso.text = "1. POSICIONAMIENTO CORRECTO"
                txtTitulo.text = "Posicionamiento Correcto"
                txtDescripcion.text = "Asegúrate de que tu VitalBand esté 1 cm por encima de la muñeca."
                img.setImageResource(R.drawable.mano)
                btnSiguiente.text = "Siguiente"
            }
            1 -> {
                txtPaso.text = "2. MONITOREO TRACKING"
                txtTitulo.text = "Monitoreo 24/7"
                txtDescripcion.text = "Registramos tus pasos, ritmo cardíaco y sueño automáticamente."
                img.setImageResource(R.drawable.runner)
                btnSiguiente.text = "Siguiente"
            }
            2 -> {
                txtPaso.text = "BIENVENIDO"
                txtTitulo.text = "Todo listo"
                txtDescripcion.text = "Comienza a usar VitalBand"
                img.setImageResource(R.drawable.logo)
                btnSiguiente.text = "Comenzar"
            }
        }
    }

    private fun actualizarDots(pagina: Int) {
        dot1.setBackgroundResource(R.drawable.dot_inactive_bg)
        dot2.setBackgroundResource(R.drawable.dot_inactive_bg)
        dot3.setBackgroundResource(R.drawable.dot_inactive_bg)

        when (pagina) {
            0 -> dot1.setBackgroundResource(R.drawable.dot_active_bg)
            1 -> dot2.setBackgroundResource(R.drawable.dot_active_bg)
            2 -> dot3.setBackgroundResource(R.drawable.dot_active_bg)
        }
    }
}