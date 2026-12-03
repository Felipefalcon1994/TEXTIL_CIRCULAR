package com.example.textilcircular.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface UsuariosApi {
    @GET("api/usuarios")
    suspend fun listar(): List<UsuarioDto>

    @POST("api/usuarios")
    suspend fun crear(@Body usuario: UsuarioDto): UsuarioDto
}

interface EmprendedorasApi {
    @GET("api/emprendedoras")
    suspend fun listar(): List<EmprendedoraDto>

    @POST("api/emprendedoras")
    suspend fun crear(@Body emprendedora: EmprendedoraDto): EmprendedoraDto

    @PUT("api/emprendedoras/{id}")
    suspend fun actualizar(
        @Path("id") id: Long,
        @Body emprendedora: EmprendedoraDto
    ): EmprendedoraDto

    @DELETE("api/emprendedoras/{id}")
    suspend fun eliminar(@Path("id") id: Long)
}

interface DonacionesApi {
    @GET("api/donaciones")
    suspend fun listar(): List<DonacionDto>

    @POST("api/donaciones")
    suspend fun crear(@Body donacion: DonacionDto): DonacionDto
}