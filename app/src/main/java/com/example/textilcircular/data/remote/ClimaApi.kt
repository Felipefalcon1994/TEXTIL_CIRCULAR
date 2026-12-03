package com.example.textilcircular.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface ClimaApi {
    @GET("v1/forecast")
    suspend fun obtenerClimaActual(
        @Query("latitude") latitud: Double = -33.0472,
        @Query("longitude") longitud: Double = -71.4425,
        @Query("current_weather") actual: Boolean = true
    ): ClimaResponseDto
}