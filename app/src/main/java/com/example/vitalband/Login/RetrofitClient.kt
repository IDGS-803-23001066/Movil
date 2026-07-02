package com.example.vitalband.Login

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {

    // Pegamos la URL que te generó ngrok (con la diagonal al final)
    private const val BASE_URL = "https://nonoperatic-stephani-ladyish.ngrok-free.dev"

    val instance: VitalBandApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        retrofit.create(VitalBandApiService::class.java)
    }
}