package com.example.textilcircular.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.remote.ClimaApi
import com.example.textilcircular.data.remote.RetrofitClient
import com.example.textilcircular.data.repository.AuthRepository
import com.example.textilcircular.data.repository.DonacionRepository
import com.example.textilcircular.data.repository.EmprendedoraRepository
import com.example.textilcircular.domain.model.Categoria
import com.example.textilcircular.util.ImageStorage
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer

// ---------------------------------------------------------------- Home

data class HomeUiState(
    val nombreUsuario: String = "",
    val totalEmprendedoras: Int = 0,
    val totalPrendasDonadas: Int = 0,
    val recientes: List<Emprendedora> = emptyList(),
    val cargandoClima: Boolean = true,
    val temperatura: String? = null,
    val viento: String? = null,
    val estadoAcopio: String = "",
    val errorClima: String? = null,
    val refrescando: Boolean = false,
    val errorSync: String? = null
)

class HomeViewModel(
    private val authRepo: AuthRepository,
    private val emprendedoraRepo: EmprendedoraRepository,
    private val donacionRepo: DonacionRepository,
    private val climaApi: ClimaApi = RetrofitClient.climaApi
) : ViewModel() {

    private data class ClimaEstado(
        val cargando: Boolean = true,
        val temperatura: String? = null,
        val viento: String? = null,
        val estado: String = "",
        val error: String? = null
    )

    private data class SyncEstado(
        val refrescando: Boolean = false,
        val error: String? = null
    )

    private val climaFlow = MutableStateFlow(ClimaEstado())
    private val syncFlow = MutableStateFlow(SyncEstado())
    private var ultimaSyncMs = 0L

    init {
        viewModelScope.launch {
            try {
                val clima = withTimeoutOrNull(10_000L) { climaApi.obtenerClimaActual().currentWeather }
                if (clima != null) {
                    climaFlow.value = ClimaEstado(
                        cargando = false,
                        temperatura = "${clima.temperature} °C",
                        viento = "${clima.windspeed} km/h",
                        estado = if (clima.weathercode <= 3) {
                            "Condiciones óptimas para recepción y feria de prendas"
                        } else {
                            "Precaución: resguardar textiles de la humedad"
                        }
                    )
                } else {
                    climaFlow.value = ClimaEstado(cargando = false, error = "Sin datos del clima")
                }
            } catch (_: Exception) {
                climaFlow.value = ClimaEstado(
                    cargando = false,
                    error = "No se pudo conectar al servicio del clima"
                )
            }
        }
    }

    fun sincronizar(forzar: Boolean = false) {
        if (syncFlow.value.refrescando) return
        val ahora = System.currentTimeMillis()
        if (!forzar && ahora - ultimaSyncMs < 4_000L) return

        viewModelScope.launch {
            syncFlow.value = SyncEstado(refrescando = true, error = null)
            try {
                val usuarioId = authRepo.sesionActual()?.usuarioId ?: 0L
                val completado = withTimeoutOrNull(25_000L) {
                    supervisorScope {
                        val errEmp = async { emprendedoraRepo.sincronizar() }
                        val errDon = async { donacionRepo.sincronizar(usuarioId) }
                        Result.success(errEmp.await() ?: errDon.await())
                    }
                }
                val resultado = if (completado == null) {
                    "El servidor tardó demasiado en responder (revisa Docker y el túnel)"
                } else {
                    completado.getOrNull()
                }
                ultimaSyncMs = System.currentTimeMillis()
                syncFlow.value = SyncEstado(refrescando = false, error = resultado)
            } catch (_: Exception) {
                syncFlow.value = SyncEstado(refrescando = false, error = "Error al actualizar datos")
            }
        }
    }

    val ui: StateFlow<HomeUiState> = combine(
        authRepo.sesion,
        emprendedoraRepo.total,
        donacionRepo.totalPrendas,
        emprendedoraRepo.todas,
        combine(climaFlow, syncFlow) { clima, sync -> clima to sync }
    ) { sesion, total, prendas, todas, (clima, sync) ->
        HomeUiState(
            nombreUsuario = sesion?.nombre?.substringBefore(" ").orEmpty(),
            totalEmprendedoras = total,
            totalPrendasDonadas = prendas,
            recientes = todas.take(5),
            cargandoClima = clima.cargando,
            temperatura = clima.temperatura,
            viento = clima.viento,
            estadoAcopio = clima.estado,
            errorClima = clima.error,
            refrescando = sync.refrescando,
            errorSync = sync.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}

// ---------------------------------------------------------------- Directorio

data class DirectorioUiState(
    val busqueda: String = "",
    val categoria: Categoria? = null,
    val soloFavoritas: Boolean = false,
    val resultados: List<Emprendedora> = emptyList(),
    val cargando: Boolean = true,
    val refrescando: Boolean = false,
    val errorSync: String? = null
)

class DirectorioViewModel(private val repo: EmprendedoraRepository) : ViewModel() {

    private val filtros = MutableStateFlow(DirectorioUiState())
    private var ultimaSyncMs = 0L

    val ui: StateFlow<DirectorioUiState> = combine(filtros, repo.todas) { f, todas ->
        val texto = f.busqueda.normalizar()
        f.copy(
            cargando = false,
            resultados = todas.filter { e ->
                (f.categoria == null || e.categoria == f.categoria.name) &&
                        (!f.soloFavoritas || e.favorita) &&
                        (texto.isEmpty() || listOf(e.nombre, e.nombreComercial, e.comuna, e.region)
                            .any { it.normalizar().contains(texto) })
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DirectorioUiState())

    fun sincronizar(forzar: Boolean = false) {
        if (filtros.value.refrescando) return
        val ahora = System.currentTimeMillis()
        if (!forzar && ahora - ultimaSyncMs < 4_000L) return

        viewModelScope.launch {
            filtros.update { it.copy(refrescando = true, errorSync = null) }
            try {
                val completado = withTimeoutOrNull(25_000L) {
                    Result.success(repo.sincronizar())
                }
                val error = if (completado == null) {
                    "El servidor tardó demasiado en responder (revisa Docker y el túnel)"
                } else {
                    completado.getOrNull()
                }
                ultimaSyncMs = System.currentTimeMillis()
                filtros.update { it.copy(refrescando = false, errorSync = error) }
            } catch (_: Exception) {
                filtros.update { it.copy(refrescando = false, errorSync = "Error al actualizar directorio") }
            }
        }
    }

    fun onBusqueda(texto: String) = filtros.update { it.copy(busqueda = texto) }

    fun onCategoria(categoria: Categoria?) = filtros.update {
        it.copy(categoria = if (it.categoria == categoria) null else categoria)
    }

    fun onSoloFavoritas() = filtros.update { it.copy(soloFavoritas = !it.soloFavoritas) }

    fun alternarFavorita(e: Emprendedora) {
        viewModelScope.launch { repo.alternarFavorita(e) }
    }

    /** Búsqueda insensible a mayúsculas y tildes ("Ñuñoa" == "nunoa"). */
    private fun String.normalizar(): String =
        Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}

// ---------------------------------------------------------------- Detalle

class DetalleViewModel(
    savedStateHandle: SavedStateHandle,
    private val repo: EmprendedoraRepository,
    private val imageStorage: ImageStorage
) : ViewModel() {

    private val id: Long = checkNotNull(savedStateHandle.get<Long>("id"))

    val emprendedora: StateFlow<Emprendedora?> = repo.observar(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _eliminada = Channel<Unit>(Channel.BUFFERED)
    val eliminada = _eliminada.receiveAsFlow()

    fun alternarFavorita() {
        val e = emprendedora.value ?: return
        viewModelScope.launch { repo.alternarFavorita(e) }
    }

    fun eliminar() {
        val e = emprendedora.value ?: return
        viewModelScope.launch {
            repo.eliminar(e)
            imageStorage.eliminar(e.fotoPath)
            _eliminada.send(Unit)
        }
    }
}

/** Mapea el nombre guardado en BD a su etiqueta legible. */
fun Emprendedora.categoriaEtiqueta(): String =
    Categoria.desdeNombre(categoria)?.etiqueta ?: categoria