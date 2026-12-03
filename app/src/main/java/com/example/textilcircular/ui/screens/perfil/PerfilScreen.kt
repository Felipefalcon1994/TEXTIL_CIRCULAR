package com.example.textilcircular.ui.screens.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.textilcircular.TextilCircularApp
import com.example.textilcircular.ui.components.BarraSuperior
import com.example.textilcircular.ui.theme.Amarillo
import com.example.textilcircular.ui.theme.Negro
import com.example.textilcircular.viewmodel.AppViewModelProvider
import com.example.textilcircular.viewmodel.SesionViewModel

private const val EMAIL_ADMIN = "admin@textilcircular.cl"

@Composable
fun PerfilScreen(
    onSesionCerrada: () -> Unit,
    onIrAdmin: () -> Unit = {},
    viewModel: SesionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val authRepo = remember(context) {
        (context.applicationContext as TextilCircularApp).container.authRepository
    }
    var confirmar by remember { mutableStateOf(false) }

    LaunchedEffect(estado) {
        if (estado is SesionViewModel.Estado.SinSesion) onSesionCerrada()
    }

    val sesion = (estado as? SesionViewModel.Estado.Activa)?.sesion
    val nombre = sesion?.nombre.orEmpty()
    val ultimoEmail by authRepo.ultimoEmail.collectAsStateWithLifecycle(initialValue = "")
    val usuario by remember(sesion?.usuarioId) {
        authRepo.observarUsuario(sesion?.usuarioId ?: -1L)
    }.collectAsStateWithLifecycle(initialValue = null)
    val email = usuario?.email?.ifBlank { ultimoEmail } ?: ultimoEmail
    val esAdmin = email.trim().equals(EMAIL_ADMIN, ignoreCase = true)

    Scaffold(topBar = { BarraSuperior("Mi perfil") }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Amarillo), contentAlignment = Alignment.Center) {
                Text(
                    nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() },
                    style = MaterialTheme.typography.headlineLarge,
                    color = Negro
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(nombre, style = MaterialTheme.typography.headlineSmall)
            if (email.isNotEmpty()) {
                Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (esAdmin) "Administradora • Textil Circular" else "Miembro de la comunidad Textil Circular",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(32.dp))

            if (esAdmin) {
                Button(
                    onClick = onIrAdmin,
                    colors = ButtonDefaults.buttonColors(containerColor = Amarillo, contentColor = Negro),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Panel de administración", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(12.dp))
            }

            OutlinedButton(
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://textilcircular.cl"))) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Language, contentDescription = null)
                Text("  Visitar textilcircular.cl")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmar = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("  Cerrar sesión", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Tus datos quedarán guardados en este dispositivo.") },
            confirmButton = {
                TextButton(onClick = { confirmar = false; viewModel.cerrarSesion() }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } }
        )
    }
}