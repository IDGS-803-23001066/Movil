package com.example.vitalband.Login

import com.google.gson.annotations.SerializedName

data class LoginResponse(
    @SerializedName("id") val id: Int,
    @SerializedName("email") val email: String,
    @SerializedName("rol") val rol: String,
    @SerializedName("nombreCompleto") val nombreCompleto: String,
    @SerializedName("perfilId") val perfilId: Int,
    @SerializedName("tokenSesionActual") val tokenSesionActual: String
)