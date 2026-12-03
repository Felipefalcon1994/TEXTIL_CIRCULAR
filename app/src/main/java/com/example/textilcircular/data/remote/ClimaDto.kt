package com.example.textilcircular.data.remote

import com.google.gson.annotations.SerializedName

data class ClimaResponseDto(
    @SerializedName("current_weather")
    val currentWeather: CurrentWeatherDto?
)

data class CurrentWeatherDto(
    @SerializedName("temperature")
    val temperature: Double,

    @SerializedName("windspeed")
    val windspeed: Double,

    @SerializedName("weathercode")
    val weathercode: Int
)