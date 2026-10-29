package com.example.nonnoapp.emergency

import android.content.Context
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.data.createEmergencyPreviewContainer
import com.example.nonnoapp.emergency.data.previewCallHelper
import com.example.nonnoapp.emergency.data.EmergencyDatabase
import com.example.nonnoapp.emergency.data.RoomEmergencyRepository
import com.example.nonnoapp.emergency.data.RoomAlertStore
import com.example.nonnoapp.emergency.data.PersistentAlertEngine
import com.example.nonnoapp.emergency.telephony.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/** Module-owned dependencies; no app session, backend or global application container. */
class EmergencyContainer internal constructor(
    val repository: EmergencyRepository,
    val alertEngine: AlertEngine,
    val simLineProvider: SimLineProvider,
    val callHelper: CallHelper,
    val demonstration: Boolean,
) {
    companion object {
        @Volatile private var instance: EmergencyContainer? = null
        internal val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Shared production dependencies; local configuration survives logout and process death. */
        fun from(context: Context): EmergencyContainer = instance ?: synchronized(this) {
            instance ?: local(context, AndroidSmsGateway(context)).also { instance = it }
        }

        /** Explicit gateway injection for emulator tests; does not replace the production singleton. */
        fun local(context: Context, gateway: SmsGateway, lines: SimLineProvider = AndroidSimLineProvider(context)): EmergencyContainer {
            val demo = gateway.demonstration
            val database = EmergencyDatabase.open(context, if (demo) "nonno-emergency-simulated.db" else "nonno-emergency.db")
            return EmergencyContainer(RoomEmergencyRepository(database),
                PersistentAlertEngine(RoomAlertStore(database), gateway, lines, applicationScope, demonstration = demo),
                lines, if (demo) previewCallHelper() else AndroidCallHelper(context), demo)
        }

        /** Independent instance for previews and tests. The caller owns its lifetime. */
        fun fake(): EmergencyContainer = createEmergencyPreviewContainer()
    }
}
