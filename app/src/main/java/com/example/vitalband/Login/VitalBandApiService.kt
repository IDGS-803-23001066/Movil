package com.example.vitalband.Login

import com.google.gson.annotations.SerializedName
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.Header

interface VitalBandApiService {

    // Apunta de forma correcta a tu controlador UsuariosApiController en .NET
    @POST("api/UsuariosApi/login")
    fun iniciarSesion(@Body request: LoginRequest): Call<LoginResponse>

    @POST("api/ConfiguracionApi/registro-paciente")
    fun registrarPacienteCompleto(@Body request: OnboardingRequest): Call<OnboardingResponse>

    @GET("api/patologias")
    fun getPatologiasCatalogo(
        @Header("Authorization") token: String
    ): Call<List<PatologiaItem>>
}

// SOLO dejamos las que no tienen archivo propio:
data class OnboardingResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("paciente_id") val pacienteId: Int?
)

data class PatologiaItem(
    @SerializedName("id") val id: Int,
    @SerializedName("nombre_enfermedad") val nombreEnfermedad: String,
    @SerializedName("descripcion") val descripcion: String?
)