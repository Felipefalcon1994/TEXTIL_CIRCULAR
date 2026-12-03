package com.example.textilcircular.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.remote.RetrofitClient
import com.example.textilcircular.data.remote.UsuarioDto
import com.example.textilcircular.data.remote.UsuariosApi
import com.example.textilcircular.data.repository.AuthRepository
import com.example.textilcircular.data.repository.DonacionRepository
import com.example.textilcircular.data.repository.EmprendedoraRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer

data class AdminUiState(
    val usuarios: List<UsuarioDto> = emptyList(),
    val usuariosFiltrados: List<UsuarioDto> = emptyList(),
    val emprendedoras: List<Emprendedora> = emptyList(),
    val emprendedorasFiltradas: List<Emprendedora> = emptyList(),
    val totalPrendas: Int = 0,
    val busqueda: String = "",
    val tabSeleccionada: Int = 0,
    val refrescando: Boolean = false,
    val errorUsuarios: String? = null
)

class AdminViewModel(
    private val authRepo: AuthRepository,
    private val emprendedoraRepo: EmprendedoraRepository,
    private val donacionRepo: DonacionRepository,
    private val usuariosApi: UsuariosApi = RetrofitClient.usuariosApi
) : ViewModel() {

    private data class EstadoLocal(
        val usuarios: List<UsuarioDto> = emptyList(),
        val busqueda: String = "",
        val tabSeleccionada: Int = 0,
        val refrescando: Boolean = false,
        val errorUsuarios: String? = null
    )

    private val estadoLocal = MutableStateFlow(EstadoLocal())

    init {
        sincronizar()
    }

    val ui: StateFlow<AdminUiState> = combine(
        estadoLocal,
        emprendedoraRepo.todas,
        donacionRepo.totalPrendas
    ) { local, emprendedoras, prendas ->
        val q = local.busqueda.normalizar()
        val usuariosFiltrados = if (q.isEmpty()) {
            local.usuarios
        } else {
            local.usuarios.filter { u ->
                listOf(u.nombre, u.rut, u.email).any { it.normalizar().contains(q) }
            }
        }
        val emprendedorasFiltradas = if (q.isEmpty()) {
            emprendedoras
        } else {
            emprendedoras.filter { e ->
                listOf(e.nombre, e.nombreComercial, e.comuna, e.region, e.email, e.telefono)
                    .any { it.normalizar().contains(q) }
            }
        }
        AdminUiState(
            usuarios = local.usuarios,
            usuariosFiltrados = usuariosFiltrados,
            emprendedoras = emprendedoras,
            emprendedorasFiltradas = emprendedorasFiltradas,
            totalPrendas = prendas,
            busqueda = local.busqueda,
            tabSeleccionada = local.tabSeleccionada,
            refrescando = local.refrescando,
            errorUsuarios = local.errorUsuarios
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminUiState())

    fun sincronizar() {
        if (estadoLocal.value.refrescando) return
        viewModelScope.launch {
            estadoLocal.update { it.copy(refrescando = true, errorUsuarios = null) }
            try {
                val usuarioId = authRepo.sesionActual()?.usuarioId ?: 0L
                coroutineScope {
                    launch {
                        try {
                            val lista = usuariosApi.listar().sortedByDescending { it.id ?: 0L }
                            estadoLocal.update { it.copy(usuarios = lista) }
                        } catch (_: Exception) {
                            estadoLocal.update {
                                it.copy(errorUsuarios = "No se pudo conectar con el servicio de usuarios")
                            }
                        }
                    }
                    launch { emprendedoraRepo.sincronizar() }
                    launch { donacionRepo.sincronizar(usuarioId) }
                }
            } finally {
                estadoLocal.update { it.copy(refrescando = false) }
            }
        }
    }

    fun onBusqueda(texto: String) = estadoLocal.update { it.copy(busqueda = texto) }
    fun onTab(index: Int) = estadoLocal.update { it.copy(tabSeleccionada = index) }

    private fun String.normalizar(): String =
        Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}