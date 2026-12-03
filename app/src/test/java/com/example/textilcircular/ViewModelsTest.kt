package com.example.textilcircular

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.example.textilcircular.data.local.dao.UsuarioDao
import com.example.textilcircular.data.local.entity.Donacion
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.local.entity.Usuario
import com.example.textilcircular.data.preferences.Sesion
import com.example.textilcircular.data.preferences.SessionManager
import com.example.textilcircular.data.remote.ClimaApi
import com.example.textilcircular.data.remote.ClimaResponseDto
import com.example.textilcircular.data.remote.CurrentWeatherDto
import com.example.textilcircular.data.remote.UsuarioDto
import com.example.textilcircular.data.remote.UsuariosApi
import com.example.textilcircular.data.repository.AuthRepository
import com.example.textilcircular.data.repository.DonacionRepository
import com.example.textilcircular.data.repository.EmprendedoraRepository
import com.example.textilcircular.data.repository.ResultadoAuth
import com.example.textilcircular.domain.model.Categoria
import com.example.textilcircular.domain.model.EstadoPrenda
import com.example.textilcircular.domain.model.REGIONES_CHILE
import com.example.textilcircular.domain.security.PasswordHasher
import com.example.textilcircular.util.ImageStorage
import com.example.textilcircular.util.LocationProvider
import com.example.textilcircular.util.ResultadoUbicacion
import com.example.textilcircular.util.Ubicacion
import com.example.textilcircular.viewmodel.DetalleViewModel
import com.example.textilcircular.viewmodel.DirectorioViewModel
import com.example.textilcircular.viewmodel.DonacionViewModel
import com.example.textilcircular.viewmodel.EmprendedoraFormViewModel
import com.example.textilcircular.viewmodel.EstadoGps
import com.example.textilcircular.viewmodel.HomeViewModel
import com.example.textilcircular.viewmodel.LoginViewModel
import com.example.textilcircular.viewmodel.RegistroViewModel
import com.example.textilcircular.viewmodel.SesionViewModel
import com.example.textilcircular.viewmodel.categoriaEtiqueta
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ------------------------------------------------------------ AuthRepository

    @Test
    fun authRepository_registrar_y_login_exitosos() = runTest {
        val usuarioDao = mockk<UsuarioDao>(relaxed = true)
        val sessionManager = mockk<SessionManager>(relaxed = true)
        val usuariosApi = mockk<UsuariosApi>()

        val sesionFlow = MutableStateFlow<Sesion?>(null)
        every { sessionManager.sesion } returns sesionFlow
        every { sessionManager.ultimoEmail } returns flowOf("belen@textil.cl")
        coEvery { usuarioDao.buscarPorEmail("fernanda@textil.cl") } returns null
        coEvery { usuariosApi.crear(any()) } returns UsuarioDto(
            id = 15L,
            nombre = "Fernanda Soto",
            rut = "12.345.678-5",
            email = "fernanda@textil.cl"
        )

        val repo = AuthRepository(usuarioDao, sessionManager, usuariosApi)
        val resRegistro = repo.registrar("Camila Soto", "12.345.678-5", "camila@textil.cl", "ClaveSegura123!")

        assertTrue(resRegistro is ResultadoAuth.Exito)
        assertEquals(15L, (resRegistro as ResultadoAuth.Exito).usuario.id)
        coVerify { sessionManager.iniciarSesion(15L, "Camila Soto", "camila@textil.cl") }

        // Intento con correo duplicado
        coEvery { usuarioDao.buscarPorEmail("camila@textil.cl") } returns resRegistro.usuario
        val resDuplicado = repo.registrar("Camila Soto", "12.345.678-5", "camila@textil.cl", "ClaveSegura123!")
        assertTrue(resDuplicado is ResultadoAuth.Error)

        // Login correcto e incorrecto
        val resLoginOk = repo.login("camila@textil.cl", "ClaveSegura123!")
        assertTrue(resLoginOk is ResultadoAuth.Exito)

        val resLoginFail = repo.login("camila@textil.cl", "ClaveMala999!")
        assertTrue(resLoginFail is ResultadoAuth.Error)

        repo.cerrarSesion()
        coVerify { sessionManager.cerrarSesion() }
    }

    // ------------------------------------------------------------ Sesion, Login y Registro

    @Test
    fun sesionViewModel_refleja_cambios_de_sesion_y_cierra_sesion() = runTest {
        val sesionFlow = MutableStateFlow<Sesion?>(null)
        val authRepo = mockk<AuthRepository>(relaxed = true)
        every { authRepo.sesion } returns sesionFlow

        val vm = SesionViewModel(authRepo)
        assertEquals(SesionViewModel.Estado.SinSesion, vm.estado.value)

        val sesion = Sesion(1L, "Ana Pérez")
        sesionFlow.value = sesion
        assertEquals(SesionViewModel.Estado.Activa(sesion), vm.estado.value)

        vm.cerrarSesion()
        coVerify { authRepo.cerrarSesion() }
    }

    @Test
    fun loginViewModel_valida_campos_y_autentica() = runTest {
        val authRepo = mockk<AuthRepository>(relaxed = true)
        every { authRepo.ultimoEmail } returns flowOf("previo@textil.cl")

        val vm = LoginViewModel(authRepo)
        assertEquals("previo@textil.cl", vm.ui.value.email.valor)

        // Envío inválido
        vm.onEmail("correo-invalido")
        vm.onPassword("")
        vm.ingresar()
        assertEquals(1, vm.ui.value.intentosInvalidos)
        assertFalse(vm.ui.value.email.esValido)

        // Error de credenciales desde repositorio
        vm.onEmail("ana@textil.cl")
        vm.onPassword("ClaveSegura123!")
        coEvery { authRepo.login("ana@textil.cl", "ClaveSegura123!") } returns ResultadoAuth.Error("Credenciales inválidas")
        vm.ingresar()
        assertEquals("Credenciales inválidas", vm.ui.value.errorGeneral)

        // Éxito
        val usuario = Usuario(1L, "Ana", "12.345.678-5", "ana@textil.cl", PasswordHasher.hash("ClaveSegura123!"))
        coEvery { authRepo.login("ana@textil.cl", "ClaveSegura123!") } returns ResultadoAuth.Exito(usuario)
        vm.ingresar()
        assertNull(vm.ui.value.errorGeneral)
        assertNotNull(vm.exito.first())
    }

    @Test
    fun registroViewModel_valida_formulario_y_registra_usuario() = runTest {
        val authRepo = mockk<AuthRepository>(relaxed = true)
        val vm = RegistroViewModel(authRepo)

        // Envío incompleto incrementa intentosInvalidos
        vm.registrar()
        assertEquals(1, vm.ui.value.intentosInvalidos)
        assertNotNull(vm.ui.value.errorTerminos)

        // Completar con datos válidos
        vm.onNombre("Camila Soto")
        vm.onRut("12345678-5")
        vm.onEmail("camila@textil.cl")
        vm.onPassword("ClaveSegura123!")
        vm.onConfirmacion("ClaveSegura123!")
        vm.onTerminos(true)

        assertEquals(4, vm.ui.value.fuerzaPassword)

        val usuario = Usuario(2L, "Camila Soto", "12.345.678-5", "camila@textil.cl", "hash")
        coEvery {
            authRepo.registrar("Camila Soto", "12.345.678-5", "camila@textil.cl", "ClaveSegura123!")
        } returns ResultadoAuth.Exito(usuario)

        vm.registrar()
        assertNotNull(vm.exito.first())
    }

    // ------------------------------------------------------------ Home, Directorio y Detalle

    @Test
    fun homeViewModel_combina_datos_locales_y_clima_externo() = runTest {
        val authRepo = mockk<AuthRepository>()
        val empRepo = mockk<EmprendedoraRepository>(relaxed = true)
        val donRepo = mockk<DonacionRepository>()
        val climaApi = mockk<ClimaApi>()

        every { authRepo.sesion } returns flowOf(Sesion(1L, "Valeria Rojas"))
        every { empRepo.total } returns flowOf(12)
        every { empRepo.todas } returns flowOf(listOf(crearEmprendedora(1L, "Valeria")))
        every { donRepo.totalPrendas } returns flowOf(45)
        coEvery { climaApi.obtenerClimaActual() } returns ClimaResponseDto(
            currentWeather = CurrentWeatherDto(
                temperature = 21.5,
                windspeed = 12.0,
                weathercode = 1
            )
        )

        val vm = HomeViewModel(authRepo, empRepo, donRepo, climaApi)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.ui.collect {} }

        val estado = vm.ui.value
        assertEquals("Valeria", estado.nombreUsuario)
        assertEquals(12, estado.totalEmprendedoras)
        assertEquals(45, estado.totalPrendasDonadas)
        assertEquals(1, estado.recientes.size)
        assertFalse(estado.cargandoClima)
        assertEquals("21.5 °C", estado.temperatura)
        assertEquals("12.0 km/h", estado.viento)
        assertEquals("Condiciones óptimas para recepción y feria de prendas", estado.estadoAcopio)
        assertNull(estado.errorClima)
    }

    @Test
    fun homeViewModel_maneja_error_de_red_en_api_externa() = runTest {
        val authRepo = mockk<AuthRepository>()
        val empRepo = mockk<EmprendedoraRepository>(relaxed = true)
        val donRepo = mockk<DonacionRepository>()
        val climaApi = mockk<ClimaApi>()

        every { authRepo.sesion } returns flowOf(null)
        every { empRepo.total } returns flowOf(0)
        every { empRepo.todas } returns flowOf(emptyList())
        every { donRepo.totalPrendas } returns flowOf(0)
        coEvery { climaApi.obtenerClimaActual() } throws IOException("Sin internet")

        val vm = HomeViewModel(authRepo, empRepo, donRepo, climaApi)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.ui.collect {} }

        assertFalse(vm.ui.value.cargandoClima)
        assertEquals("No se pudo conectar al servicio del clima", vm.ui.value.errorClima)
        assertNull(vm.ui.value.temperatura)
    }

    @Test
    fun directorioViewModel_filtra_por_texto_categoria_y_favoritas() = runTest {
        val catPrimera = Categoria.entries.first()
        val catSegunda = Categoria.entries.last()
        val lista = listOf(
            crearEmprendedora(1L, "Sofía", comuna = "Ñuñoa", categoria = catPrimera.name, favorita = true),
            crearEmprendedora(2L, "Elena", comuna = "Quilpué", categoria = catSegunda.name, favorita = false)
        )
        val repo = mockk<EmprendedoraRepository>(relaxed = true)
        every { repo.todas } returns flowOf(lista)

        val vm = DirectorioViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.ui.collect {} }

        assertEquals(2, vm.ui.value.resultados.size)

        // Búsqueda sin tildes encuentra "Ñuñoa"
        vm.onBusqueda("nunoa")
        assertEquals(1, vm.ui.value.resultados.size)
        assertEquals("Sofía", vm.ui.value.resultados.first().nombre)

        // Filtro por categoría y toggle
        vm.onBusqueda("")
        vm.onCategoria(catSegunda)
        assertEquals(1, vm.ui.value.resultados.size)
        vm.onCategoria(catSegunda) // desactiva filtro
        assertEquals(2, vm.ui.value.resultados.size)

        // Filtro favoritas y alternar
        vm.onSoloFavoritas()
        assertEquals(1, vm.ui.value.resultados.size)
        vm.alternarFavorita(lista.first())
        coVerify { repo.alternarFavorita(lista.first()) }
        assertTrue(lista.first().categoriaEtiqueta().isNotEmpty())
    }

    @Test
    fun detalleViewModel_alterna_favorita_y_elimina() = runTest {
        val emp = crearEmprendedora(7L, "Marta").copy(fotoPath = "/tmp/foto.jpg")
        val repo = mockk<EmprendedoraRepository>(relaxed = true)
        val imageStorage = mockk<ImageStorage>(relaxed = true)
        every { repo.observar(7L) } returns flowOf(emp)

        val vm = DetalleViewModel(SavedStateHandle(mapOf("id" to 7L)), repo, imageStorage)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.emprendedora.collect {} }

        assertEquals("Marta", vm.emprendedora.value?.nombre)

        vm.alternarFavorita()
        coVerify { repo.alternarFavorita(emp) }

        vm.eliminar()
        coVerify { repo.eliminar(emp) }
        verify { imageStorage.eliminar("/tmp/foto.jpg") }
        assertNotNull(vm.eliminada.first())
    }

    // ------------------------------------------------------------ Formularios

    @Test
    fun emprendedoraFormViewModel_gps_camara_validacion_y_guardado() = runTest {
        val repo = mockk<EmprendedoraRepository>(relaxed = true)
        val authRepo = mockk<AuthRepository>(relaxed = true)
        val imageStorage = mockk<ImageStorage>(relaxed = true)
        val locationProvider = mockk<LocationProvider>()

        coEvery { authRepo.sesionActual() } returns Sesion(3L, "Paula")
        coEvery { repo.guardar(any()) } returns 55L

        val vm = EmprendedoraFormViewModel(SavedStateHandle(), repo, authRepo, imageStorage, locationProvider)

        // Intento inválido sin datos
        vm.guardar()
        assertEquals(1, vm.ui.value.intentosInvalidos)
        assertNotNull(vm.ui.value.errorFoto)

        // GPS denegado y luego exitoso
        vm.permisoUbicacionDenegado()
        assertTrue(vm.ui.value.gps is EstadoGps.Error)

        val ubicacionMock = mockk<Ubicacion> {
            every { latitud } returns -33.0472
            every { longitud } returns -71.4425
            every { comuna } returns "Quilpué"
            every { region } returns REGIONES_CHILE.first()
        }
        coEvery { locationProvider.obtenerUbicacion() } returns ResultadoUbicacion.Exito(ubicacionMock)
        vm.obtenerUbicacion()
        assertTrue(vm.ui.value.gps is EstadoGps.Obtenida)
        assertEquals("Quilpué", vm.ui.value.comuna.valor)

        // Cámara simulada
        val tempFile = File.createTempFile("foto_emp", ".jpg").apply {
            writeText("bytes_imagen")
            deleteOnExit()
        }
        every { imageStorage.crearArchivoParaCamara() } returns (tempFile to mockk<Uri>(relaxed = true))
        vm.prepararFotoCamara()
        vm.resultadoCamara(true)
        assertEquals(tempFile.absolutePath, vm.ui.value.fotoPath)

        // Completar campos restantes y guardar
        vm.onNombre("Paula Méndez")
        vm.onNombreComercial("Retazos del Sur")
        vm.onCategoria(Categoria.entries.first())
        vm.onRegion(REGIONES_CHILE.first())
        vm.onTelefono("912345678")
        vm.onEmail("paula@retazos.cl")
        vm.onInstagram("@retazos_sur")
        vm.onDescripcion("Taller dedicado al suprarreciclaje de prendas de mezclilla.")

        vm.guardar()
        assertEquals(55L, vm.guardado.first())
        coVerify { repo.guardar(any()) }
    }

    @Test
    fun donacionViewModel_precarga_sesion_valida_y_envia_donacion() = runTest {
        val donRepo = mockk<DonacionRepository>(relaxed = true)
        val authRepo = mockk<AuthRepository>(relaxed = true)
        val locationProvider = mockk<LocationProvider>()

        every { authRepo.sesion } returns flowOf(Sesion(4L, "Diego Castro"))
        coEvery { authRepo.sesionActual() } returns Sesion(4L, "Diego Castro")
        every { donRepo.deUsuario(4L) } returns flowOf(emptyList<Donacion>())
        coEvery { locationProvider.obtenerUbicacion() } returns ResultadoUbicacion.GpsDesactivado

        val vm = DonacionViewModel(donRepo, authRepo, locationProvider)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.historial.collect {} }

        assertEquals("Diego Castro", vm.ui.value.nombreContacto.valor)

        // Envío inválido
        vm.enviar()
        assertEquals(1, vm.ui.value.intentosInvalidos)

        // GPS desactivado
        vm.obtenerUbicacion()
        assertTrue(vm.ui.value.gps is EstadoGps.Error)

        // Formulario válido
        vm.onTelefono("987654321")
        vm.onRegion(REGIONES_CHILE.first())
        vm.onComuna("Viña del Mar")
        vm.onTipoPrenda("Chaquetas")
        vm.onCantidad("5")
        vm.onEstado(EstadoPrenda.entries.first())
        vm.onComentario("En buen estado y limpias")

        vm.enviar()
        assertTrue(vm.ui.value.mostrarExito)
        coVerify { donRepo.registrar(any()) }

        vm.cerrarExito()
        assertFalse(vm.ui.value.mostrarExito)
    }

    private fun crearEmprendedora(
        id: Long,
        nombre: String,
        comuna: String = "Quilpué",
        categoria: String = Categoria.entries.first().name,
        favorita: Boolean = false
    ) = Emprendedora(
        id = id,
        nombre = nombre,
        nombreComercial = "Taller $nombre",
        categoria = categoria,
        region = REGIONES_CHILE.first(),
        comuna = comuna,
        telefono = "912345678",
        email = "contacto@taller.cl",
        instagram = null,
        descripcion = "Confección circular",
        fotoPath = null,
        latitud = null,
        longitud = null,
        favorita = favorita,
        creadaPor = 1L,
        fechaRegistro = 1_700_000_000_000L
    )
}