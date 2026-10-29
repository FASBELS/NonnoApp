package com.example.nonnoapp.emergency.data

import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.domain.PERU_EMERGENCY_NUMBERS
import com.example.nonnoapp.emergency.telephony.FakeCallHelper
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider

/** Explicit test/preview fixtures; production routes always use EmergencyContainer.from(context). */
internal fun createEmergencyPreviewContainer(): EmergencyContainer {
    val repository = FakeEmergencyRepository()
    val lines = FakeSimLineProvider()
    return EmergencyContainer(repository, FakeAlertEngine(repository, lines), lines, previewCallHelper(), true)
}

internal fun previewCallHelper() = FakeCallHelper(PERU_EMERGENCY_NUMBERS)
