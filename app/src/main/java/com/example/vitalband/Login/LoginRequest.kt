package com.example.vitalband.Login

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("Email") val email: String,       // 👈 Forzamos que viaje como "Email"
    @SerializedName("Password") val password: String  // 👈 Forzamos que viaje como "Password"
)