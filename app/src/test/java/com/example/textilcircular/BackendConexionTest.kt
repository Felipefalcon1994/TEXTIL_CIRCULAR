package com.example.textilcircular

import com.example.textilcircular.data.remote.DonacionDto
import com.example.textilcircular.data.remote.DonacionesApi
import com.example.textilcircular.data.remote.EmprendedoraDto
import com.example.textilcircular.data.remote.EmprendedorasApi
import com.example.textilcircular.data.remote.UsuarioDto
import com.example.textilcircular.data.remote.UsuariosApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BackendConexionTest {

    private fun <T> crearApi(puerto: Int, servicio: Class<T>): T =
        Retrofit.Builder()
            .baseUrl("http://localhost:$puerto/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(servicio)
    @org.junit.Ignore("Requiere Docker activo")

    @Test
    fun probarEndToEndMicroserviciosDocker() = runBlocking {
        val usuariosApi = crearApi(8081, UsuariosApi::class.java)
        val emprendedorasApi = crearApi(8082, EmprendedorasApi::class.java)
        val donacionesApi = crearApi(8083, DonacionesApi::class.java)

        // 1. ms-usuarios (8081): POST y GET
        val usuarioCreado = usuariosApi.crear(
            UsuarioDto(
                nombre = "Test Docker",
                rut = "12.345.678-5",
                email = "docker_${System.currentTimeMillis()}@textilcircular.cl"
            )
        )
        assertNotNull("ms-usuarios debe devolver un ID generado por MySQL", usuarioCreado.id)
        val usuarios = usuariosApi.listar()
        assertTrue(usuarios.isNotEmpty())

        // 2. ms-emprendedoras (8082): POST, GET y DELETE de limpieza
        val emprendedoraCreada = emprendedorasApi.crear(
            EmprendedoraDto(
                nombre = "Camila Prueba",
                nombreComercial = "Taller Test",
                categoria = "UPCYCLING",
                region = "Valparaíso",
                comuna = "Quilpué",
                telefono = "912345678",
                email = "taller@textilcircular.cl",
                descripcion = "Prueba de integración desde JVM"
            )
        )
        val idEmp = emprendedoraCreada.id
        assertNotNull("ms-emprendedoras debe devolver un ID", idEmp)
        val emprendedoras = emprendedorasApi.listar()
        assertTrue(emprendedoras.any { it.id == idEmp })
        emprendedorasApi.eliminar(idEmp!!)

        // 3. ms-donaciones (8083): POST y GET
        val donacionCreada = donacionesApi.crear(
            DonacionDto(
                nombreContacto = "Camila Prueba",
                telefono = "912345678",
                comuna = "Quilpué",
                tipoPrenda = "Poleras",
                cantidad = 3,
                estado = "BUENO"
            )
        )
        assertNotNull("ms-donaciones debe devolver un ID", donacionCreada.id)
        val donaciones = donacionesApi.listar()
        assertTrue(donaciones.isNotEmpty())

        println("OK -> Usuario ID=${usuarioCreado.id} (total=${usuarios.size})")
        println("OK -> Emprendedora ID=$idEmp creada y eliminada correctamente")
        println("OK -> Donación ID=${donacionCreada.id} (total=${donaciones.size})")
    }
}