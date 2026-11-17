package com.example.nonnoapp.features.emergency

import android.content.Context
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

class EmergencyContainer
private constructor(
    val repository: EmergencyRepository,
    val alertEngine: AlertEngine,
    val simLineProvider: SimLineProvider,
    val callHelper: CallHelper,
) {
    companion object {
        @Volatile private var instance: EmergencyContainer? = null
        internal val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun from(context: Context): EmergencyContainer =
            instance
                ?: synchronized(this) {
                    instance ?: create(context.applicationContext).also { instance = it }
                }

        private fun create(context: Context): EmergencyContainer {
            val database = EmergencyDatabase.open(context)
            val lines = AndroidSimLineProvider(context)
            return EmergencyContainer(
                RoomEmergencyRepository(database),
                PersistentAlertEngine(
                    RoomAlertStore(database),
                    AndroidSmsGateway(context),
                    lines,
                    applicationScope,
                ),
                lines,
                AndroidCallHelper(context),
            )
        }
    }
}
