package com.example.nonnoapp.emergency.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.SmsDispatch
import com.example.nonnoapp.emergency.telephony.SmsReport
import com.example.nonnoapp.emergency.telephony.SmsReportKind
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmergencyDatabaseAndroidTest {
    @Test fun sqliteReopenPreservesReservationAndCallbacksCompleteIt() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "emergency-instrumented-${java.util.UUID.randomUUID()}.db"
        var database = Room.databaseBuilder(context, EmergencyDatabase::class.java, name).build()
        try {
            val repo = RoomEmergencyRepository(database)
            repo.saveContact(ContactoEmergencia("test", "Prueba", "999111222", true))
            repo.saveConfiguration(ConfiguracionAlerta("Prueba sin envío", "Referencia"))
            val alert = AlertaLocal("alert", 1, OrigenAlerta.PRUEBA, "Prueba sin envío", "Referencia", 1,
                listOf(ResultadoDestinatario("test", "Prueba", "+51999111222")))
            assertNull(RoomAlertStore(database).reserve(PreparedAlert(alert,
                listOf(SmsDispatch("test-token", "+51999111222", 1, listOf("Sin envío real"))), Long.MAX_VALUE), false))
            database.close()
            database = Room.databaseBuilder(context, EmergencyDatabase::class.java, name).build()
            val store = RoomAlertStore(database)
            assertEquals("alert", store.activeAlertId.first())
            store.report(SmsReport("test-token", 0, SmsReportKind.SENT, true))
            assertNull(store.activeAlertId.first())
            assertEquals(EstadoDestinatario.ENVIADO, store.find("alert")!!.destinatarios.single().estado)
            assertEquals("Referencia", RoomEmergencyRepository(database).configuration.first()!!.referenciaDomicilio)
        } finally { database.close(); context.deleteDatabase(name) }
    }
}
