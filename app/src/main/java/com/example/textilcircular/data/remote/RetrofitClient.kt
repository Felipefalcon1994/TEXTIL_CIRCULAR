package com.example.textilcircular.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val URL_USUARIOS = " https://w1s7307c-8081.brs.devtunnels.ms/"
    private const val URL_EMPRENDEDORAS = "https://w1s7307c-8082.brs.devtunnels.ms/"
    private const val URL_DONACIONES = "https://w1s7307c-8083.brs.devtunnels.ms/"
    private const val URL_CLIMA = "https://api.open-meteo.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun crearRetrofit(baseUrl: String): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    val usuariosApi: UsuariosApi by lazy {
        crearRetrofit(URL_USUARIOS).create(UsuariosApi::class.java)
    }

    val emprendedorasApi: EmprendedorasApi by lazy {
        crearRetrofit(URL_EMPRENDEDORAS).create(EmprendedorasApi::class.java)
    }

    val donacionesApi: DonacionesApi by lazy {
        crearRetrofit(URL_DONACIONES).create(DonacionesApi::class.java)
    }

    val climaApi: ClimaApi by lazy {
        crearRetrofit(URL_CLIMA).create(ClimaApi::class.java)
    }
}