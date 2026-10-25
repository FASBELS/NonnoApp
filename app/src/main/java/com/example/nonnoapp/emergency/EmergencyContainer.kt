package com.example.nonnoapp.emergency

import android.content.Context
import com.example.nonnoapp.emergency.data.FakeAlertEngine
import com.example.nonnoapp.emergency.data.FakeEmergencyRepository
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.FakeCallHelper
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider

/** Module-owned dependencies; no app session, backend or global application container. */
class EmergencyContainer private constructor(
    val repository: EmergencyRepository,
    val alertEngine: AlertEngine,
    val simLineProvider: SimLineProvider,
    val callHelper: CallHelper,
    val demonstration: Boolean,
) {
    companion object {
        @Volatile private var instance: EmergencyContainer? = null

        /** Shared by route/activity for this process. Currently always uses empty Fake* data. */
        @Suppress("UNUSED_PARAMETER")
        fun from(context: Context): EmergencyContainer = instance ?: synchronized(this) {
            instance ?: fake().also { instance = it }
        }

        /** Independent instance for previews and tests. The caller owns its lifetime. */
        fun fake(): EmergencyContainer {
            val repository = FakeEmergencyRepository()
            val lines = FakeSimLineProvider()
            return EmergencyContainer(repository, FakeAlertEngine(repository, lines), lines, FakeCallHelper(), true)
        }
    }
}
