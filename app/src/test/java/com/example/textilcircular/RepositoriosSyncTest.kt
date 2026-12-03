package com.example.textilcircular

import com.example.textilcircular.data.local.dao.DonacionDao
import com.example.textilcircular.data.local.dao.EmprendedoraDao
import com.example.textilcircular.data.local.entity.Donacion
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.remote.DonacionDto
import com.example.textilcircular.data.remote.DonacionesApi
import com.example.textilcircular.data.remote.EmprendedoraDto
import com.example.textilcircular.data.remote.EmprendedorasApi
import com.example.textilcircular.data.repository.DonacionRepository
import com.example.textilcircular.data.repository.EmprendedoraRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RepositoriosSyncTest {

    // ------------------------------------------------------------ Emprendedoras

    @Test
    fun emprendedora_guardar_online_usa_id_remoto_y_persiste_en_room() = runBlocking {
        val dao = FakeEmprendedoraDao()
        val api = FakeEmprendedorasApi(siguienteIdRemoto = 42L)
        val repo = EmprendedoraRepository(dao, api)

        val nueva = crearEmprendedoraEjemplo(id = 0L, nombre = "Camila Soto")
        val idGuardado = repo.guardar(nueva)

        assertEquals(42L, idGuardado)
        val enRoom = dao.obtenerPorId(42L)
        assertEquals("Camila Soto", enRoom?.nombre)
        assertEquals(1, dao.observarTodas().first().size)
    }

    @Test
    fun emprendedora_guardar_offline_respalda_en_room_sin_lanzar_excepcion() = runBlocking {
        val dao = FakeEmprendedoraDao()
        val api = FakeEmprendedorasApi(fallarRed = true)
        val repo = EmprendedoraRepository(dao, api)

        val nueva = crearEmprendedoraEjemplo(id = 0L, nombre = "Valeria Rojas")
        val idLocal = repo.guardar(nueva)

        assertEquals(1L, idLocal)
        assertEquals("Valeria Rojas", dao.obtenerPorId(1L)?.nombre)
    }

    @Test
    fun emprendedora_sincronizar_descarga_remotas_y_preserva_datos_locales() = runBlocking {
        val dao = FakeEmprendedoraDao()
        // Registro previo en Room con metadatos solo locales (favorita, foto, instagram)
        dao.upsert(
            crearEmprendedoraEjemplo(id = 10L, nombre = "Nombre Antiguo").copy(
                favorita = true,
                fotoPath = "/storage/foto_local.jpg",
                instagram = "@taller_circular"
            )
        )

        val api = FakeEmprendedorasApi().apply {
            remotas.add(
                EmprendedoraDto(
                    id = 10L,
                    nombre = "Nombre Actualizado Remoto",
                    nombreComercial = "Taller Circular",
                    categoria = "UPCYLING",
                    region = "Valparaíso",
                    comuna = "Quilpué",
                    telefono = "912345678",
                    email = "contacto@taller.cl",
                    descripcion = "Descripción desde MySQL"
                )
            )
            remotas.add(
                EmprendedoraDto(
                    id = 11L,
                    nombre = "Nueva Emprendedora",
                    nombreComercial = "Hilos Verdes",
                    categoria = "REPARACION",
                    region = "Valparaíso",
                    comuna = "Viña del Mar",
                    telefono = "987654321",
                    email = "hola@hilosverdes.cl",
                    descripcion = "Arreglos textiles"
                )
            )
        }

        val repo = EmprendedoraRepository(dao, api)
        repo.sincronizar()

        val todas = dao.observarTodas().first()
        assertEquals(2, todas.size)

        val actualizada = dao.obtenerPorId(10L)!!
        assertEquals("Nombre Actualizado Remoto", actualizada.nombre)
        assertTrue(actualizada.favorita)
        assertEquals("/storage/foto_local.jpg", actualizada.fotoPath)
        assertEquals("@taller_circular", actualizada.instagram)
    }

    @Test
    fun emprendedora_editar_y_eliminar_sincronizan_api_y_room() = runBlocking {
        val dao = FakeEmprendedoraDao()
        val api = FakeEmprendedorasApi()
        val repo = EmprendedoraRepository(dao, api)

        val inicial = crearEmprendedoraEjemplo(id = 5L, nombre = "Original")
        dao.upsert(inicial)

        repo.guardar(inicial.copy(nombre = "Editada"))
        assertEquals("Editada", dao.obtenerPorId(5L)?.nombre)
        assertEquals(1, api.actualizacionesRealizadas)

        repo.eliminar(inicial)
        assertNull(dao.obtenerPorId(5L))
        assertEquals(listOf(5L), api.eliminacionesRealizadas)
    }

    // ------------------------------------------------------------ Donaciones

    @Test
    fun donacion_registrar_online_y_sincronizar_historial() = runBlocking {
        val dao = FakeDonacionDao()
        val api = FakeDonacionesApi(siguienteIdRemoto = 88L).apply {
            remotas.add(
                DonacionDto(
                    id = 50L,
                    nombreContacto = "Ana Pérez",
                    telefono = "911112222",
                    comuna = "Quilpué",
                    tipoPrenda = "Chaquetas",
                    cantidad = 4,
                    estado = "BUENO"
                )
            )
        }
        val repo = DonacionRepository(dao, api)

        // 1. Descarga donaciones previas desde ms-donaciones
        repo.sincronizar(usuarioId = 7L)
        assertEquals(1, repo.deUsuario(7L).first().size)

        // 2. Registra una nueva donación online
        val idCreado = repo.registrar(
            Donacion(
                usuarioId = 7L,
                nombreContacto = "Ana Pérez",
                telefono = "911112222",
                region = "Valparaíso",
                comuna = "Quilpué",
                tipoPrenda = "Pantalones",
                cantidad = 6,
                estado = "EXCELENTE"
            )
        )

        assertEquals(88L, idCreado)
        assertEquals(2, repo.deUsuario(7L).first().size)
        assertEquals(10, repo.totalPrendas.first())
    }

    @Test
    fun donacion_registrar_offline_guarda_en_room_local() = runBlocking {
        val dao = FakeDonacionDao()
        val api = FakeDonacionesApi(fallarRed = true)
        val repo = DonacionRepository(dao, api)

        val idLocal = repo.registrar(
            Donacion(
                usuarioId = 3L,
                nombreContacto = "Luis Díaz",
                telefono = "933334444",
                region = "Metropolitana",
                comuna = "Providencia",
                tipoPrenda = "Poleras",
                cantidad = 5,
                estado = "BUENO"
            )
        )

        assertEquals(1L, idLocal)
        assertEquals(5, repo.totalPrendas.first())
    }

    // ------------------------------------------------------------ Helpers y Fakes

    private fun crearEmprendedoraEjemplo(id: Long, nombre: String) = Emprendedora(
        id = id,
        nombre = nombre,
        nombreComercial = "Marca Circular",
        categoria = "UPCYLING",
        region = "Valparaíso",
        comuna = "Quilpué",
        telefono = "912345678",
        email = "emprendedora@textil.cl",
        instagram = null,
        descripcion = "Confección sustentable",
        fotoPath = null,
        latitud = null,
        longitud = null,
        favorita = false,
        creadaPor = 1L,
        fechaRegistro = 1_700_000_000_000L
    )

    private class FakeEmprendedoraDao : EmprendedoraDao {
        private val items = MutableStateFlow<List<Emprendedora>>(emptyList())
        private var nextId = 1L

        override fun observarTodas(): Flow<List<Emprendedora>> = items
        override fun contar(): Flow<Int> = items.map { it.size }
        override fun observarPorId(id: Long): Flow<Emprendedora?> = items.map { l -> l.find { it.id == id } }
        override suspend fun obtenerPorId(id: Long): Emprendedora? = items.value.find { it.id == id }

        override suspend fun upsertTodas(entidades: List<Emprendedora>) {
            entidades.forEach { upsert(it) }
        }

        override suspend fun upsert(e: Emprendedora): Long {
            items.update { actual ->
                val sinPrevio = actual.filterNot { it.id == e.id }
                sinPrevio + e
            }
            return e.id
        }

        override suspend fun insertar(e: Emprendedora): Long {
            val idAsignado = if (e.id == 0L) nextId++ else e.id
            upsert(e.copy(id = idAsignado))
            return idAsignado
        }

        override suspend fun actualizar(e: Emprendedora) {
            upsert(e)
        }

        override suspend fun eliminar(e: Emprendedora) {
            items.update { actual -> actual.filterNot { it.id == e.id } }
        }

        override suspend fun marcarFavorita(id: Long, favorita: Boolean) {
            items.update { actual ->
                actual.map { if (it.id == id) it.copy(favorita = favorita) else it }
            }
        }
    }

    private class FakeEmprendedorasApi(
        private val siguienteIdRemoto: Long = 100L,
        var fallarRed: Boolean = false
    ) : EmprendedorasApi {
        val remotas = mutableListOf<EmprendedoraDto>()
        var actualizacionesRealizadas = 0
        val eliminacionesRealizadas = mutableListOf<Long>()

        override suspend fun listar(): List<EmprendedoraDto> {
            if (fallarRed) throw IOException("Sin conexión con ms-emprendedoras")
            return remotas.toList()
        }

        override suspend fun crear(emprendedora: EmprendedoraDto): EmprendedoraDto {
            if (fallarRed) throw IOException("Sin conexión con ms-emprendedoras")
            val creada = emprendedora.copy(id = siguienteIdRemoto)
            remotas.add(creada)
            return creada
        }

        override suspend fun actualizar(id: Long, emprendedora: EmprendedoraDto): EmprendedoraDto {
            if (fallarRed) throw IOException("Sin conexión con ms-emprendedoras")
            actualizacionesRealizadas++
            return emprendedora.copy(id = id)
        }

        override suspend fun eliminar(id: Long) {
            if (fallarRed) throw IOException("Sin conexión con ms-emprendedoras")
            eliminacionesRealizadas.add(id)
        }
    }

    private class FakeDonacionDao : DonacionDao {
        private val items = MutableStateFlow<List<Donacion>>(emptyList())
        private var nextId = 1L

        override fun totalPrendas(): Flow<Int> = items.map { l -> l.sumOf { it.cantidad } }
        override fun observarPorUsuario(usuarioId: Long): Flow<List<Donacion>> =
            items.map { l -> l.filter { it.usuarioId == usuarioId } }

        override suspend fun upsertTodas(entidades: List<Donacion>) {
            entidades.forEach { upsert(it) }
        }

        override suspend fun upsert(d: Donacion): Long {
            items.update { actual -> actual.filterNot { it.id == d.id } + d }
            return d.id
        }

        override suspend fun insertar(d: Donacion): Long {
            val idAsignado = if (d.id == 0L) nextId++ else d.id
            upsert(d.copy(id = idAsignado))
            return idAsignado
        }
    }

    private class FakeDonacionesApi(
        private val siguienteIdRemoto: Long = 200L,
        var fallarRed: Boolean = false
    ) : DonacionesApi {
        val remotas = mutableListOf<DonacionDto>()

        override suspend fun listar(): List<DonacionDto> {
            if (fallarRed) throw IOException("Sin conexión con ms-donaciones")
            return remotas.toList()
        }

        override suspend fun crear(donacion: DonacionDto): DonacionDto {
            if (fallarRed) throw IOException("Sin conexión con ms-donaciones")
            val creada = donacion.copy(id = siguienteIdRemoto)
            remotas.add(creada)
            return creada
        }
    }
}