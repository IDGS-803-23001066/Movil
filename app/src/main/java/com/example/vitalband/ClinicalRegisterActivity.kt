package com.example.vitalband

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.vitalband.ConecxionBluethoot.BiometricFilterActivity
import com.example.vitalband.ConecxionBluethoot.ConnectActivity
import com.example.vitalband.Login.ContactoEmergenciaDTO
import com.example.vitalband.Login.OnboardingRequest
import com.example.vitalband.Login.OnboardingResponse
import com.example.vitalband.Login.PatologiaItem
import com.example.vitalband.Login.RetrofitClient
import com.google.android.material.textfield.TextInputEditText
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Calendar
import java.util.Locale

class ClinicalRegisterActivity : AppCompatActivity() {

    private val TAG = "ClinicalRegister"
    private val listaPatologiasSeleccionadas = mutableListOf<Int>()

    private var emailRegistrado: String = ""
    private var passwordRegistrado: String = ""

    private lateinit var etNombrePaciente: TextInputEditText
    private lateinit var etFechaNacimiento: TextInputEditText
    private lateinit var etTipoSangre: TextInputEditText
    private lateinit var etPeso: TextInputEditText
    private lateinit var etAltura: TextInputEditText
    private lateinit var rgGenero: RadioGroup
    private lateinit var containerPatologias: LinearLayout
    private lateinit var etHistorialMedico: TextInputEditText // Nuevo campo
    private lateinit var etNombreContacto: TextInputEditText
    private lateinit var etParentescoContacto: TextInputEditText
    private lateinit var etTelefonoContacto: TextInputEditText
    private lateinit var btnGuardarFicha: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clinical_register)

        etNombrePaciente = findViewById(R.id.etNombrePaciente)
        etFechaNacimiento = findViewById(R.id.etFechaNacimiento)
        etTipoSangre = findViewById(R.id.etTipoSangre)
        etPeso = findViewById(R.id.etPeso)
        etAltura = findViewById(R.id.etAltura)
        rgGenero = findViewById(R.id.rgGenero)
        containerPatologias = findViewById(R.id.containerPatologias)
        etHistorialMedico = findViewById(R.id.etHistorialMedico) // Nuevo campo
        etNombreContacto = findViewById(R.id.etNombreContacto)
        etParentescoContacto = findViewById(R.id.etParentescoContacto)
        etTelefonoContacto = findViewById(R.id.etTelefonoContacto)
        btnGuardarFicha = findViewById(R.id.btnGuardarFicha)

        emailRegistrado = intent.getStringExtra("EXTRA_EMAIL") ?: ""
        passwordRegistrado = intent.getStringExtra("EXTRA_PASSWORD") ?: ""

        // Configurar el Calendario al dar click en el campo de fecha
        etFechaNacimiento.setOnClickListener {
            mostrarCalendario()
        }

        cargarCatologoPatologias()

        btnGuardarFicha.setOnClickListener {
            ejecutarRegistroCompletoWeb()
        }
    }

    private fun mostrarCalendario() {
        val calendar = Calendar.getInstance()
        val año = calendar.get(Calendar.YEAR)
        val mes = calendar.get(Calendar.MONTH)
        val dia = calendar.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            // Formato AAAA-MM-DD requerido habitualmente por bases de datos sql/C#
            val fechaFormateada = String.format(Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
            etFechaNacimiento.setText(fechaFormateada)
        }, año, mes, dia)

        datePickerDialog.show()
    }

    private fun cargarCatologoPatologias() {
        val apiService = RetrofitClient.instance

        apiService.getPatologiasCatalogo("Bearer estatico_o_vacio").enqueue(object : Callback<List<PatologiaItem>> {
            override fun onResponse(call: Call<List<PatologiaItem>>, response: Response<List<PatologiaItem>>) {
                val listaEnfermedades = response.body()
                if (response.isSuccessful && listaEnfermedades != null) {
                    containerPatologias.removeAllViews()
                    for (patologia in listaEnfermedades) {
                        val checkBox = CheckBox(this@ClinicalRegisterActivity).apply {
                            text = patologia.nombreEnfermedad
                            id = patologia.id
                            textSize = 15f
                            // 🎨 CORREGIDO: Aseguramos color de texto oscuro para que se lea bien en el fondo blanco
                            setTextColor(resources.getColor(R.color.black, theme))
                            setPadding(8, 16, 8, 16)
                            setOnCheckedChangeListener { _, isChecked ->
                                if (isChecked) listaPatologiasSeleccionadas.add(patologia.id)
                                else listaPatologiasSeleccionadas.remove(patologia.id)
                            }
                        }
                        containerPatologias.addView(checkBox)
                    }
                }
            }
            override fun onFailure(call: Call<List<PatologiaItem>>, t: Throwable) {
                Log.e(TAG, "Error al cargar catálogo: ${t.message}")
            }
        })
    }

    private fun ejecutarRegistroCompletoWeb() {
        val nombreInput = etNombrePaciente.text.toString().trim()
        val fechaNacimientoInput = etFechaNacimiento.text.toString().trim()
        val tipoSangreInput = etTipoSangre.text.toString().trim()
        val pesoInput = etPeso.text.toString().trim().toFloatOrNull() ?: 0.0f
        val alturaInput = etAltura.text.toString().trim().toFloatOrNull() ?: 0.0f
        val historialMedicoInput = etHistorialMedico.text.toString().trim() // Nuevo campo

        val generoInput = when (rgGenero.checkedRadioButtonId) {
            R.id.rbMasculino -> "M"
            R.id.rbFemenino -> "F"
            R.id.rbOtro -> "Otro"
            else -> ""
        }

        val nombreContacto = etNombreContacto.text.toString().trim()
        val parentescoContacto = etParentescoContacto.text.toString().trim()
        val telefonoContacto = etTelefonoContacto.text.toString().trim()

        if (nombreInput.isEmpty() || fechaNacimientoInput.isEmpty() || generoInput.isEmpty() ||
            tipoSangreInput.isEmpty() || pesoInput == 0.0f || alturaInput == 0.0f ||
            nombreContacto.isEmpty() || telefonoContacto.isEmpty()) {
            Toast.makeText(this, "Por favor, completa todos los campos obligatorios", Toast.LENGTH_SHORT).show()
            return
        }

        val contactoEmergenciaDTO = ContactoEmergenciaDTO(
            nombre = nombreContacto,
            parentesco = parentescoContacto,
            telefono = telefonoContacto,
            prioridad = 1
        )

        // 1. Elimina la línea antigua que creaba el 'val contactoEmergenciaDTO = ...'

// 2. Modifica la creación de la petición para mandarle todos los datos planos:
        val requestCompleto = OnboardingRequest(
            email = emailRegistrado,
            password = passwordRegistrado,
            nombre = nombreInput,
            fechaNacimiento = fechaNacimientoInput,
            genero = generoInput,
            tipoSangre = tipoSangreInput,
            pesoKg = pesoInput,
            alturaCm = alturaInput,
            patologiasIds = listaPatologiasSeleccionadas,
            breveHistorial = historialMedicoInput,

            // Pasamos las variables directas que extrajiste de tus EditTexts
            nombreContacto = nombreContacto,
            parentescoContacto = parentescoContacto,
            telefonoContacto = telefonoContacto
        )
        btnGuardarFicha.isEnabled = false
        btnGuardarFicha.text = "Procesando Registro..."

        RetrofitClient.instance.registrarPacienteCompleto(requestCompleto).enqueue(object : Callback<OnboardingResponse> {
            override fun onResponse(call: Call<OnboardingResponse>, response: Response<OnboardingResponse>) {
                btnGuardarFicha.isEnabled = true
                btnGuardarFicha.text = "Finalizar Onboarding"

                val cuerpo = response.body()
                if (response.isSuccessful) {
                    Toast.makeText(this@ClinicalRegisterActivity, "¡Ficha guardada con éxito!", Toast.LENGTH_LONG).show()

                    val prefs = getSharedPreferences("auth_session", Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        putBoolean("isLogged", true)
                        putInt("user_id", requestCompleto.hashCode())
                        // Asegúrate de persistir aquí también el token_sesion si tu API de Onboarding lo genera
                        apply()
                    }

                    val idPacienteDevuelto = cuerpo?.pacienteId ?: 0

                    // 🚀 CORREGIDO: Redirección directa hacia la pantalla de conexión Bluetooth
                    val intent = Intent(this@ClinicalRegisterActivity, ConnectActivity::class.java).apply {
                        putExtra("PACIENTE_ID", idPacienteDevuelto)
                    }
                    startActivity(intent)

                    // 🔥 Crucial: Limpia todo el árbol de pantallas previas (Login, Register, Onboarding)
                    finishAffinity()
                } else {
                    // 🚀 ESTO TE DIRÁ EN EL LOGCAT QUÉ CAMPO MANDASTE MAL
                    val cuerpoError = response.errorBody()?.string() ?: "Error desconocido"
                    Log.e("ClinicalRegister", "Error del servidor C#: $cuerpoError")

                    Toast.makeText(this@ClinicalRegisterActivity, "Error del servidor: Revisar Logcat", Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<OnboardingResponse>, t: Throwable) {
                btnGuardarFicha.isEnabled = true
                btnGuardarFicha.text = "Finalizar Onboarding"
                Toast.makeText(this@ClinicalRegisterActivity, "Fallo de conexión: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}