package com.example.nonnoapp.features.emergency

import android.content.Context
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.data.RemoteEmergency
import com.example.nonnoapp.features.emergency.data.EmergencyDatabase
import com.example.nonnoapp.features.emergency.data.PersistentAlertEngine
import com.example.nonnoapp.features.emergency.data.RoomAlertStore
import com.example.nonnoapp.features.emergency.data.RoomEmergencyRepository
import com.example.nonnoapp.features.emergency.domain.AlertEngine
import com.example.nonnoapp.features.emergency.domain.CallHelper
import com.example.nonnoapp.features.emergency.domain.EmergencyRepository
import com.example.nonnoapp.features.emergency.domain.SimLineProvider
import com.example.nonnoapp.features.emergency.telephony.AndroidCallHelper
import com.example.nonnoapp.features.emergency.telephony.AndroidSimLineProvider
import com.example.nonnoapp.features.emergency.telephony.AndroidSmsGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import java.io.File
import java.util.UUID

class EmergencyContainer
private constructor(
    val repository: EmergencyRepository,
    val alertEngine: AlertEngine,
    val simLineProvider: SimLineProvider,
    val callHelper: CallHelper,
    val remote: RemoteEmergency,
) {
    internal val alertMutex = Mutex()

    companion object {
        private val instances = mutableMapOf<String, EmergencyContainer>()
        internal val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Synchronized
        fun from(context: Context, owner: String): EmergencyContainer {
            val id = UUID.fromString(owner).toString()
            return instances.getOrPut(id) { create(context.applicationContext as NonnoApplication, id) }
        }

        fun legacyOwner(context: Context): String? =
            context.getSharedPreferences("nonno_emergency_owner", Context.MODE_PRIVATE)
                .getString("legacy_owner", null)

        private fun create(context: NonnoApplication, owner: String): EmergencyContainer {
            val legacyName = "nonno-emergency.db"
            val prefs = context.getSharedPreferences("nonno_emergency_owner", Context.MODE_PRIVATE)
            if (legacyOwner(context) == null &&
                context.sessions.remembered()?.user?.let { it.id == owner && it.role == "ELDER" } == true &&
                File(context.noBackupFilesDir, legacyName).exists()
            ) {
                check(prefs.edit().putString("legacy_owner", owner).commit())
            }
            val name = if (legacyOwner(context) == owner) legacyName else "nonno-emergency-$owner.db"
            val database = EmergencyDatabase.open(context, name)
            val remote = context.emergencyRemote(owner)
            val lines = AndroidSimLineProvider(context)
            return EmergencyContainer(
                RoomEmergencyRepository(database),
                PersistentAlertEngine(
                    RoomAlertStore(database),
                    AndroidSmsGateway(context, owner),
                    lines,
                    applicationScope,
                    syncedRecipients = {
                        remote.contacts.value.takeIf { it.identityRegistered }
                            ?.contacts?.mapNotNull { it.local() }
                    },
                    syncedSettings = { remote.contacts.value.settings },
                ),
                lines,
                AndroidCallHelper(context),
                remote,
            )
        }
    }
}
