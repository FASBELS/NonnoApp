package com.example.nonnoapp.feature.adultomayor

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.core.database.NonnoDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MigrationTest {
    @Test fun actualizaV1SinBorrarSolicitudNiReferenciaDeAudio() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val old = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE solicitudes (id TEXT NOT NULL PRIMARY KEY, operationId TEXT NOT NULL, propietarioId TEXT NOT NULL, categoria TEXT NOT NULL, descripcion TEXT NOT NULL, referencia TEXT NOT NULL, consentimiento INTEGER NOT NULL, audioArchivo TEXT, audioDuracionMs INTEGER, estadoServidor TEXT, sincronizacion TEXT NOT NULL, origen TEXT NOT NULL, creadaEn INTEGER NOT NULL)")
                    db.execSQL("CREATE UNIQUE INDEX index_solicitudes_operationId ON solicitudes(operationId)")
                    db.execSQL("INSERT INTO solicitudes VALUES ('legacy','op1','owner','ALIMENTOS','Necesito comprar frutas','Parque principal',1,'nota.m4a',5000,NULL,'PENDIENTE_LOCAL','LOCAL',123)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Not used")
            }).build())
        old.writableDatabase; old.close()
        val migrated = Room.databaseBuilder(context, NonnoDatabase::class.java, name).addMigrations(NonnoDatabase.MIGRATION_1_2).build()
        try {
            val row = migrated.solicitudes().porId("legacy")
            assertNotNull(row); assertEquals("nota.m4a", row?.audioArchivo)
            assertEquals(123L, row?.actualizadaEn); assertNull(row?.serverId)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
}
