package com.example.nonnoapp.features.emergency.telephony

import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import org.junit.Assert.*
import org.junit.Test

class SmsTransportTest {
    private val alert = AlertaLocal("id", 1, OrigenAlerta.PANTALLA,
        "Ven al café", "Puerta 2", null, emptyList())

    @Test fun alarmRequiresExactHeaderContentAndTrustedNumber() {
        val allowed = listOf("+51900000001")
        assertTrue(matchesOfflineSms(alert.smsBody(), "900 000 001", allowed))
        assertFalse(matchesOfflineSms(alert.smsBody(), "900000002", allowed))
        assertFalse(matchesOfflineSms("Re: " + alert.smsBody(), "900000001", allowed))
        assertFalse(matchesOfflineSms(SMS_ALERT_HEADER, "900000001", allowed))
    }

    @Test fun preservesTextAndReference() {
        assertEquals("NONNO ALERTA DE EMERGENCIA\nVen al café\nReferencia: Puerta 2", alert.smsBody())
        assertEquals("NONNO ALERTA DE EMERGENCIA\nVen al café", alert.copy(referenciaDomicilio = "").smsBody())
    }

    @Test fun fallbackCountsGsmSeptetsInsteadOfSplittingAt67() {
        val text = alert.smsBody().padEnd(72, 'a')
        assertEquals(listOf(text), splitForSms(text))
        assertEquals(1, splitForSms("^".repeat(80)).size)
        assertEquals(2, splitForSms("^".repeat(81)).size)
        assertEquals(listOf(153, 8), splitForSms("a".repeat(161)).map { it.length })
    }

    @Test fun unicodeNeverBreaksSurrogates() {
        assertEquals(1, splitForSms("á".repeat(70)).size)
        val text = "á".repeat(66) + "🙂" + "a".repeat(5)
        val parts = splitForSms(text)
        assertEquals(text, parts.joinToString(""))
        assertEquals(66, parts.first().length)
        assertTrue(parts.all { it.length <= 67 && !it.last().isHighSurrogate() })
    }
}
