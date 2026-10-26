package com.example.nonnoapp.emergency.telephony

import android.content.Intent
import com.example.nonnoapp.emergency.domain.ResultadoLlamada
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidCallHelperTest {
    @Test fun opensDialerWithoutPlacingACall() {
        val app = RuntimeEnvironment.getApplication()
        val helper = AndroidCallHelper(app)
        assertEquals(ResultadoLlamada.MarcadorAbierto, helper.dial("999111222"))
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel", intent.data!!.scheme)
        assertEquals("+51999111222", intent.data!!.schemeSpecificPart)
        assertEquals(setOf("105", "106", "115", "116"), helper.officialNumbers.map { it.telefono }.toSet())
    }

    @Test fun allOfficialShortcutsOpenDialerAndWaitForUserConfirmation() {
        val app = RuntimeEnvironment.getApplication()
        val helper = AndroidCallHelper(app)
        helper.officialNumbers.forEach { number ->
            assertEquals(ResultadoLlamada.MarcadorAbierto, helper.dialOfficial(number.id))
            val intent = shadowOf(app).nextStartedActivity
            assertEquals(Intent.ACTION_DIAL, intent.action)
            assertEquals(number.telefono, intent.data!!.schemeSpecificPart)
        }
    }

    @Test fun refusesUnknownOfficialNumbersAndUnsafeDialStrings() {
        val helper = AndroidCallHelper(RuntimeEnvironment.getApplication())
        assertTrue(helper.dialOfficial("inventado") is ResultadoLlamada.NoDisponible)
        assertTrue(helper.dial("*21*999111222#") is ResultadoLlamada.NoDisponible)
    }
}
