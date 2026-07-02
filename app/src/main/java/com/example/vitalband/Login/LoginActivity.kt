package com.example.vitalband.Login

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.vitalband.ClinicalRegisterActivity
import com.example.vitalband.ConecxionBluethoot.ConnectActivity
import com.example.vitalband.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {

    private lateinit var etUser: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var btnLogin: MaterialButton
    private lateinit var btnRegister: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 🛡️ CONTROL DE SESIÓN AUTOMÁTICO AL ABRIR LA APP
        val prefs = getSharedPreferences("auth_session", Context.MODE_PRIVATE)
        if (prefs.getBoolean("isLogged", false)) {
            // Si ya estaba logueado de antes, brinca directo al buscador Bluetooth
            goToConnectActivity()
            return
        }

        setContentView(R.layout.activity_login)

        etUser = findViewById(R.id.etUser)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)

        // ⚡ ACCIÓN AL PRESIONAR EL BOTÓN INICIAR SESIÓN
        btnLogin.setOnClickListener {
            val email = etUser.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Por favor, llena todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Ingresa un correo electrónico válido", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false
            btnLogin.text = "Conectando..."

            val loginData = LoginRequest(email, password)

            RetrofitClient.instance.iniciarSesion(loginData).enqueue(object : Callback<LoginResponse> {
                override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "Iniciar Sesión"

                    val respuestaServidor = response.body()

                    if (response.isSuccessful && respuestaServidor != null) {

                        Log.d("LoginOK", "Usuario ID: ${respuestaServidor.id}, Perfil ID de .NET: ${respuestaServidor.perfilId}")

                        // Guardamos todos los datos en SharedPreferences de forma segura
                        prefs.edit().apply {
                            putBoolean("isLogged", true)
                            putInt("user_id", respuestaServidor.id)
                            putString("user_email", respuestaServidor.email)
                            putString("user_rol", respuestaServidor.rol)
                            putString("user_name", respuestaServidor.nombreCompleto)
                            putInt("perfil_id", respuestaServidor.perfilId)
                            putString("token_sesion", respuestaServidor.tokenSesionActual)
                            apply()
                        }

                        Toast.makeText(this@LoginActivity, "¡Bienvenido ${respuestaServidor.nombreCompleto}!", Toast.LENGTH_SHORT).show()

                        // 🚀 COMPROBACIÓN MAESTRA DE RUTA:
                        // Si perfilId es > 0, significa que ya llenó su ficha clínica anteriormente en el sistema.
                        if (respuestaServidor.perfilId > 0) {
                            Log.d("LoginFlow", "Usuario antiguo detectado -> Enviando a ConnectActivity")
                            goToConnectActivity()
                        } else {
                            // Si es un usuario nuevo en el sistema que no tiene ficha clínica creada
                            Log.d("LoginFlow", "Usuario nuevo sin expediente -> Enviando a ClinicalRegisterActivity")
                            goToClinicalRegister()
                        }

                    } else {
                        Toast.makeText(this@LoginActivity, "Correo o contraseña incorrectos", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "Iniciar Sesión"
                    Toast.makeText(this@LoginActivity, "Fallo de red o servidor: ${t.message}", Toast.LENGTH_LONG).show()
                }
            })
        }

        btnRegister.setOnClickListener {
            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)
        }
    }

    private fun goToClinicalRegister() {
        startActivity(Intent(this, ClinicalRegisterActivity::class.java))
        finish()
    }

    private fun goToConnectActivity() {
        startActivity(Intent(this, ConnectActivity::class.java))
        finish()
    }
}