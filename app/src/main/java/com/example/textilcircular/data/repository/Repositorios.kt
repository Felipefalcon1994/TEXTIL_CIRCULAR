package com.example.textilcircular.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Base64
import com.example.textilcircular.data.local.dao.DonacionDao
import com.example.textilcircular.data.local.dao.EmprendedoraDao
import com.example.textilcircular.data.local.dao.UsuarioDao
import com.example.textilcircular.data.local.entity.Donacion
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.local.entity.Usuario
import com.example.textilcircular.data.preferences.Sesion
import com.example.textilcircular.data.preferences.SessionManager
import com.example.textilcircular.data.remote.DonacionDto
import com.example.textilcircular.data.remote.DonacionesApi
import com.example.textilcircular.data.remote.EmprendedoraDto
import com.example.textilcircular.data.remote.EmprendedorasApi
import com.example.textilcircular.data.remote.RetrofitClient
import com.example.textilcircular.data.remote.UsuarioDto
import com.example.textilcircular.data.remote.UsuariosApi
import com.example.textilcircular.domain.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

sealed interface ResultadoAuth {
    data class Exito(val usuario: Usuario) : ResultadoAuth
    data class Error(val mensaje: String) : ResultadoAuth
}

class AuthRepository(
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager,
    private val usuariosApi: UsuariosApi = RetrofitClient.usuariosApi
) {
    val sesion: Flow<Sesion?> = sessionManager.sesion
    val ultimoEmail: Flow<String> = sessionManager.ultimoEmail

    fun observarUsuario(id: Long): Flow<Usuario?> = usuarioDao.observarPorId(id)

    suspend fun registrar(nombre: String, rut: String, email: String, password: String): ResultadoAuth =
        withContext(Dispatchers.IO) {
            val emailNormalizado = email.trim().lowercase()
            if (usuarioDao.buscarPorEmail(emailNormalizado) != null) {
                return@withContext ResultadoAuth.Error("Ya existe una cuenta con ese correo")
            }

            val hash = PasswordHasher.hash(password)
            val dto = UsuarioDto(
                nombre = nombre.trim(),
                rut = rut.trim(),
                email = emailNormalizado,
                passwordHash = hash
            )

            val idRemoto = try {
                usuariosApi.crear(dto).id
            } catch (_: Exception) {
                null
            }

            val usuario = Usuario(
                id = idRemoto ?: 0L,
                nombre = dto.nombre,
                rut = dto.rut,
                email = dto.email,
                passwordHash = hash
            )

            val idFinal = if (idRemoto != null) {
                usuarioDao.upsert(usuario)
                idRemoto
            } else {
                usuarioDao.insertar(usuario)
            }

            val guardado = usuario.copy(id = idFinal)
            sessionManager.iniciarSesion(idFinal, guardado.nombre, guardado.email)
            ResultadoAuth.Exito(guardado)
        }

    suspend fun login(email: String, password: String): ResultadoAuth = withContext(Dispatchers.IO) {
        val emailNormalizado = email.trim().lowercase()
        val local = usuarioDao.buscarPorEmail(emailNormalizado)
        if (local != null) {
            if (!PasswordHasher.verificar(password, local.passwordHash)) {
                return@withContext ResultadoAuth.Error("Correo o contraseña incorrectos")
            }
            sessionManager.iniciarSesion(local.id, local.nombre, local.email)
            return@withContext ResultadoAuth.Exito(local)
        }

        // Si la cuenta se creó en otro teléfono, buscarla en ms-usuarios
        val listaRemota = try {
            usuariosApi.listar()
        } catch (_: Exception) {
            return@withContext ResultadoAuth.Error("No se pudo conectar al servidor. Revisa tu conexión o el túnel.")
        }

        val remoto = listaRemota.find { it.email.trim().equals(emailNormalizado, ignoreCase = true) }
            ?: return@withContext ResultadoAuth.Error("Correo o contraseña incorrectos")

        if (!remoto.passwordHash.isNullOrBlank() &&
            !PasswordHasher.verificar(password, remoto.passwordHash)
        ) {
            return@withContext ResultadoAuth.Error("Correo o contraseña incorrectos")
        }

        val usuarioSincronizado = Usuario(
            id = remoto.id ?: 0L,
            nombre = remoto.nombre,
            rut = remoto.rut,
            email = emailNormalizado,
            passwordHash = remoto.passwordHash ?: PasswordHasher.hash(password)
        )
        val idFinal = if (remoto.id != null) {
            usuarioDao.upsert(usuarioSincronizado)
            remoto.id
        } else {
            usuarioDao.insertar(usuarioSincronizado)
        }
        val guardado = usuarioSincronizado.copy(id = idFinal)
        sessionManager.iniciarSesion(idFinal, guardado.nombre, guardado.email)
        ResultadoAuth.Exito(guardado)
    }

    suspend fun sesionActual(): Sesion? = sessionManager.sesion.first()

    suspend fun cerrarSesion() = sessionManager.cerrarSesion()
}

class EmprendedoraRepository(
    private val dao: EmprendedoraDao,
    private val api: EmprendedorasApi = RetrofitClient.emprendedorasApi
) {
    val todas: Flow<List<Emprendedora>> = dao.observarTodas()
    val total: Flow<Int> = dao.contar()

    fun observar(id: Long): Flow<Emprendedora?> = dao.observarPorId(id)
    suspend fun obtener(id: Long): Emprendedora? = dao.obtenerPorId(id)

    suspend fun sincronizar(): String? = withContext(Dispatchers.IO) {
        try {
            val remotas = api.listar()
            val entidades = remotas.mapNotNull { dto ->
                val idRemoto = dto.id ?: return@mapNotNull null
                val local = dao.obtenerPorId(idRemoto)
                val rutaFoto = guardarFotoRemota(idRemoto, dto.fotoBase64) ?: local?.fotoPath
                Emprendedora(
                    id = idRemoto,
                    nombre = dto.nombre,
                    nombreComercial = dto.nombreComercial,
                    categoria = dto.categoria,
                    region = dto.region,
                    comuna = dto.comuna,
                    telefono = dto.telefono,
                    email = dto.email,
                    instagram = local?.instagram,
                    descripcion = dto.descripcion,
                    fotoPath = rutaFoto,
                    latitud = local?.latitud,
                    longitud = local?.longitud,
                    favorita = local?.favorita ?: false,
                    creadaPor = local?.creadaPor ?: 0L,
                    fechaRegistro = local?.fechaRegistro ?: System.currentTimeMillis()
                )
            }
            if (entidades.isNotEmpty()) {
                dao.upsertTodas(entidades)
            }
            null
        } catch (_: Exception) {
            "Sin conexión con el servidor de emprendedoras"
        }
    }

    suspend fun guardar(e: Emprendedora): Long = withContext(Dispatchers.IO) {
        val dto = e.toDto()
        if (e.id == 0L) {
            val idRemoto = try {
                api.crear(dto).id
            } catch (_: Exception) {
                null
            }
            if (idRemoto != null) {
                dao.upsert(e.copy(id = idRemoto))
                idRemoto
            } else {
                dao.insertar(e)
            }
        } else {
            try {
                api.actualizar(e.id, dto)
            } catch (_: Exception) {
                // Continúa guardando cambios localmente
            }
            dao.actualizar(e)
            e.id
        }
    }

    suspend fun eliminar(e: Emprendedora) = withContext(Dispatchers.IO) {
        try {
            if (e.id != 0L) api.eliminar(e.id)
        } catch (_: Exception) {
            // Continúa eliminando localmente
        }
        dao.eliminar(e)
    }

    suspend fun alternarFavorita(e: Emprendedora) = dao.marcarFavorita(e.id, !e.favorita)

    private fun Emprendedora.toDto() = EmprendedoraDto(
        id = if (id == 0L) null else id,
        nombre = nombre,
        nombreComercial = nombreComercial,
        categoria = categoria,
        region = region,
        comuna = comuna,
        telefono = telefono,
        email = email,
        descripcion = descripcion,
        fotoBase64 = comprimirArchivoABase64(fotoPath)
    )

    private fun comprimirArchivoABase64(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val archivo = File(path)
        if (!archivo.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(archivo.absolutePath, bounds)
            val maxLado = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxLado / sampleSize > 800) {
                sampleSize *= 2
            }
            val opciones = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = BitmapFactory.decodeFile(archivo.absolutePath, opciones) ?: return null
            val rotado = corregirOrientacion(archivo.absolutePath, original)
            val salida = ByteArrayOutputStream()
            rotado.compress(Bitmap.CompressFormat.JPEG, 70, salida)
            if (rotado !== original) original.recycle()
            rotado.recycle()
            Base64.encodeToString(salida.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun corregirOrientacion(path: String, bitmap: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(path)
            val orientacion = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val grados = when (orientacion) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> return bitmap
            }
            val matrix = Matrix().apply { postRotate(grados) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun guardarFotoRemota(id: Long, base64: String?): String? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempDir = File(System.getProperty("java.io.tmpdir") ?: return null)
            val archivo = File(tempDir, "emp_remota_$id.jpg")
            archivo.writeBytes(bytes)
            archivo.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}

class DonacionRepository(
    private val dao: DonacionDao,
    private val api: DonacionesApi = RetrofitClient.donacionesApi
) {
    val totalPrendas: Flow<Int> = dao.totalPrendas()
    fun deUsuario(usuarioId: Long): Flow<List<Donacion>> = dao.observarPorUsuario(usuarioId)

    suspend fun sincronizar(usuarioId: Long): String? = withContext(Dispatchers.IO) {
        try {
            val remotas = api.listar()
            val entidades = remotas.mapNotNull { dto ->
                val idRemoto = dto.id ?: return@mapNotNull null
                Donacion(
                    id = idRemoto,
                    usuarioId = usuarioId,
                    nombreContacto = dto.nombreContacto,
                    telefono = dto.telefono,
                    region = "",
                    comuna = dto.comuna,
                    tipoPrenda = dto.tipoPrenda,
                    cantidad = dto.cantidad,
                    estado = dto.estado
                )
            }
            if (entidades.isNotEmpty()) {
                dao.upsertTodas(entidades)
            }
            null
        } catch (_: Exception) {
            "Sin conexión con el servidor de donaciones"
        }
    }

    suspend fun registrar(d: Donacion): Long = withContext(Dispatchers.IO) {
        val dto = DonacionDto(
            nombreContacto = d.nombreContacto,
            telefono = d.telefono,
            comuna = d.comuna,
            tipoPrenda = d.tipoPrenda,
            cantidad = d.cantidad,
            estado = d.estado
        )
        val idRemoto = try {
            api.crear(dto).id
        } catch (_: Exception) {
            null
        }
        if (idRemoto != null) {
            dao.upsert(d.copy(id = idRemoto))
            idRemoto
        } else {
            dao.insertar(d)
        }
    }
}