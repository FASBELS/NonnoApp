package com.example.nonnoapp

import android.app.Application
import androidx.room.Room
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.core.network.CommunityApi
import com.example.nonnoapp.core.session.SessionStore
import com.example.nonnoapp.features.elder.data.remote.RetrofitSolicitudesRemotas
import com.example.nonnoapp.features.elder.data.sync.ProveedorSesion
import com.example.nonnoapp.features.elder.data.sync.ProveedorSincronizacionAdulto
import com.example.nonnoapp.features.elder.data.sync.SesionAdulto
import com.example.nonnoapp.features.elder.data.sync.SincronizadorSolicitudes
import com.example.nonnoapp.features.elder.integration.AdultoMayorRuntime
import com.example.nonnoapp.features.emergency.data.RemoteEmergency
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

open class NonnoApplication : Application(), ProveedorSincronizacionAdulto {
    override fun onCreate() {
        super.onCreate()
        com.example.nonnoapp.features.emergency.telephony.enqueueEmergencyRecovery(this)
    }

    val backgroundScope =
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
        )
    val pushChanges = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 64)
    val sessions by lazy { SessionStore(this) }
    open val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }
    val api by lazy { CommunityApi(client, sessions) }
    private val database by lazy {
        Room.databaseBuilder(this, NonnoDatabase::class.java, "nonno_requests.db")
            .addMigrations(NonnoDatabase.MIGRATION_1_2)
            .build()
    }
    private val runtimes = mutableMapOf<String, AdultoMayorRuntime>()
    private val emergencyRemotes = mutableMapOf<String, RemoteEmergency>()

    @Synchronized
    fun emergencyRemote(owner: String): RemoteEmergency =
        emergencyRemotes.getOrPut(owner) { RemoteEmergency(this, owner) }

    @Synchronized
    fun adultRuntime(owner: String): AdultoMayorRuntime =
        runtimes.getOrPut(owner) {
            AdultoMayorRuntime(
                this,
                database,
                owner,
                ProveedorSesion {
                    sessions
                        .current()
                        ?.takeIf { it.user.id == owner }
                        ?.let { SesionAdulto(owner, it.token) }
                },
                RetrofitSolicitudesRemotas.crear(ApiEnvironment.baseUrl, client),
                File(filesDir, "community/$owner/audio"),
            )
        }

    override fun sincronizadorAdulto(owner: String): SincronizadorSolicitudes? =
        sessions
            .current()
            ?.takeIf { it.user.id == owner && it.user.role == "ELDER" }
            ?.let { adultRuntime(owner).motor }

    fun closeLocalSession() {
        sessions.session.value?.user?.id?.let { id ->
            synchronized(this) { runtimes.remove(id)?.cerrarSesion() }
        }
        sessions.clear()
    }
}
