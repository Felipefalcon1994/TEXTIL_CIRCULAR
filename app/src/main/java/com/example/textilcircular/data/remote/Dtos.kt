package com.example.textilcircular.data.remote

data class UsuarioDto(
    val id: Long? = null,
    val nombre: String,
    val rut: String,
    val email: String,
    val passwordHash: String? = null
)

data class EmprendedoraDto(
    val id: Long? = null,
    val nombre: String,
    val nombreComercial: String,
    val categoria: String,
    val region: String,
    val comuna: String,
    val telefono: String,
    val email: String,
    val descripcion: String,
    val fotoBase64: String? = null
)

data class DonacionDto(
    val id: Long? = null,
    val nombreContacto: String,
    val telefono: String,
    val comuna: String,
    val tipoPrenda: String,
    val cantidad: Int,
    val estado: String
)