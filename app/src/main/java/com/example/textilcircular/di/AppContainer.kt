package com.example.textilcircular.di

import android.content.Context
import com.example.textilcircular.data.local.AppDatabase
import com.example.textilcircular.data.preferences.SessionManager
import com.example.textilcircular.data.remote.RetrofitClient
import com.example.textilcircular.data.repository.AuthRepository
import com.example.textilcircular.data.repository.DonacionRepository
import com.example.textilcircular.data.repository.EmprendedoraRepository
import com.example.textilcircular.util.ImageStorage
import com.example.textilcircular.util.LocationProvider

/** Inyección de dependencias manual: un único lugar donde se construyen las capas de datos. */
class AppContainer(context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val sessionManager = SessionManager(context)

    val authRepository = AuthRepository(
        usuarioDao = database.usuarioDao(),
        sessionManager = sessionManager,
        usuariosApi = RetrofitClient.usuariosApi
    )
    val emprendedoraRepository = EmprendedoraRepository(
        dao = database.emprendedoraDao(),
        api = RetrofitClient.emprendedorasApi
    )
    val donacionRepository = DonacionRepository(
        dao = database.donacionDao(),
        api = RetrofitClient.donacionesApi
    )
    val imageStorage = ImageStorage(context)
    val locationProvider = LocationProvider(context)
}