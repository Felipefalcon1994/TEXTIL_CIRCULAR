package com.example.textilcircular.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.textilcircular.data.local.entity.Emprendedora
import com.example.textilcircular.data.remote.UsuarioDto
import com.example.textilcircular.ui.components.BannerError
import com.example.textilcircular.ui.components.BarraSuperior
import com.example.textilcircular.ui.components.EstadoVacio
import com.example.textilcircular.ui.components.FotoLocal
import com.example.textilcircular.ui.theme.Cyan
import com.example.textilcircular.viewmodel.AdminViewModel
import com.example.textilcircular.viewmodel.AppViewModelProvider
import com.example.textilcircular.viewmodel.categoriaEtiqueta

@Composable
fun AdminScreen(
    onVolver: () -> Unit,
    onVerDetalle: (Long) -> Unit,
    viewModel: AdminViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            BarraSuperior("Panel Administración", onVolver = onVolver) {
                IconButton(
                    onClick = viewModel::sincronizar,
                    enabled = !ui.refrescando
                ) {
                    if (ui.refrescando) {
                        CircularProgressIndicator(
                            color = Cyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Actualizar registros",
                            tint = Cyan
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Resumen de métricas generales
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiAdmin(Icons.Filled.People, ui.usuarios.size.toString(), "Usuarios", Modifier.weight(1f))
                KpiAdmin(Icons.Filled.Storefront, ui.emprendedoras.size.toString(), "Emprendedoras", Modifier.weight(1f))
                KpiAdmin(Icons.Filled.Inventory2, ui.totalPrendas.toString(), "Prendas", Modifier.weight(1f))
            }

            OutlinedTextField(
                value = ui.busqueda,
                onValueChange = viewModel::onBusqueda,
                placeholder = { Text("Filtrar por nombre, RUT, correo o comuna") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (ui.busqueda.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onBusqueda("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(8.dp))

            TabRow(selectedTabIndex = ui.tabSeleccionada) {
                Tab(
                    selected = ui.tabSeleccionada == 0,
                    onClick = { viewModel.onTab(0) },
                    text = { Text("Usuarios (${ui.usuariosFiltrados.size})") }
                )
                Tab(
                    selected = ui.tabSeleccionada == 1,
                    onClick = { viewModel.onTab(1) },
                    text = { Text("Emprendedoras (${ui.emprendedorasFiltradas.size})") }
                )
            }

            if (ui.tabSeleccionada == 0) {
                BannerError(
                    mensaje = ui.errorUsuarios,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                if (!ui.refrescando && ui.usuariosFiltrados.isEmpty()) {
                    EstadoVacio(
                        icono = Icons.Filled.People,
                        titulo = "Sin usuarios para mostrar",
                        mensaje = "Cuando se registren cuentas en la app aparecerán aquí."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(ui.usuariosFiltrados, key = { it.id ?: it.email.hashCode().toLong() }) { usuario ->
                            TarjetaUsuarioAdmin(usuario)
                        }
                    }
                }
            } else {
                if (!ui.refrescando && ui.emprendedorasFiltradas.isEmpty()) {
                    EstadoVacio(
                        icono = Icons.Filled.Storefront,
                        titulo = "Sin emprendimientos",
                        mensaje = "Aún no hay emprendimientos registrados."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(ui.emprendedorasFiltradas, key = { it.id }) { emp ->
                            TarjetaEmprendedoraAdmin(emp) { onVerDetalle(emp.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiAdmin(icono: ImageVector, valor: String, etiqueta: String, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TarjetaUsuarioAdmin(u: UsuarioDto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(u.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "#${u.id ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("RUT: ${u.rut}", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(u.email, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun TarjetaEmprendedoraAdmin(e: Emprendedora, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FotoLocal(
                    path = e.fotoPath,
                    descripcion = "Foto de ${e.nombreComercial}",
                    iconoRespaldo = Icons.Filled.Checkroom,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        e.categoriaEtiqueta().uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(e.nombreComercial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Emprendedora: ${e.nombre}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                Text("${e.comuna}, ${e.region}", style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                Text("+56 ${e.telefono}  •  ${e.email}", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                e.descripcion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}