package com.example.vitalband.Login

import com.google.gson.annotations.SerializedName

// 📦 Objeto contenedor unificado para el Onboarding completo
data class OnboardingRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("fechaNacimiento") val fechaNacimiento: String,

    // El backend espera "Sexo" con 'S' mayúscula
    @SerializedName("Sexo") val genero: String,

    @SerializedName("tipoSangre") val tipoSangre: String,
    @SerializedName("pesoKg") val pesoKg: Float,
    @SerializedName("alturaCm") val alturaCm: Float,
    @SerializedName("patologiasIds") val patologiasIds: List<Int>,
    @SerializedName("breveHistorial") val breveHistorial: String,

    // Datos del contacto de emergencia desglosados directamente en la raíz
    @SerializedName("NombreContacto") val nombreContacto: String,
    @SerializedName("ParentescoContacto") val parentescoContacto: String,
    @SerializedName("TelefonoContacto") val telefonoContacto: String
)


// 🛠️ AL AGREGARLA AQUÍ, SE SOLUCIONA EL ERROR EN ROJO DE "ContactoEmergenciaDTO"
data class ContactoEmergenciaDTO(
    @SerializedName("nombre") val nombre: String,
    @SerializedName("parentesco") val parentesco: String,
    @SerializedName("telefono") val telefono: String,
    @SerializedName("prioridad") val prioridad: Int = 1
)




/*
package com.example.vitalband.Login

import com.google.gson.annotations.SerializedName

// Objeto contenedor principal para enviar todo el registro clínico en un solo POST
data class OnboardingRequest(
    @SerializedName("usuario_id") val usuarioId: Int,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("fecha_nacimiento") val fechaNacimiento: String, // Formato "YYYY-MM-DD"
    @SerializedName("genero") val genero: String, // "M", "F", "Otro"
    @SerializedName("tipo_sangre") val tipoSangre: String,
    @SerializedName("peso_kg") val pesoKg: Float,
    @SerializedName("altura_cm") val alturaCm: Float,
    @SerializedName("patologias_ids") val patologiasIds: List<Int>, // Para la tabla intermedia PACIENTES_PATOLOGIAS
    @SerializedName("contacto_emergencia") val contactoEmergencia: ContactoEmergenciaDTO
)

data class ContactoEmergenciaDTO(
    @SerializedName("nombre") val nombre: String,
    @SerializedName("parentesco") val parentesco: String,
    @SerializedName("telefono") val telefono: String,
    @SerializedName("prioridad") val prioridad: Int = 1 // Por defecto 1 según el script SQL
)



// Modelo para precargar dinámicamente las enfermedades en los CheckBoxes del celular
data class PatologiaItem(
    @SerializedName("id") val id: Int,
    @SerializedName("nombre_enfermedad") val nombreEnfermedad: String,
    @SerializedName("descripcion") val descripcion: String?
)

 */