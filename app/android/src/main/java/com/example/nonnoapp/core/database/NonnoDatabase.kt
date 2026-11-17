package com.example.nonnoapp.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.nonnoapp.features.elder.data.SolicitudDao
import com.example.nonnoapp.features.elder.data.SolicitudEntity

@Database(entities = [SolicitudEntity::class], version = 2, exportSchema = true)
abstract class NonnoDatabase : RoomDatabase() {
    abstract fun solicitudes(): SolicitudDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE solicitudes ADD COLUMN serverId TEXT")
                    db.execSQL("ALTER TABLE solicitudes ADD COLUMN audioRemotoId TEXT")
                    db.execSQL(
                        "ALTER TABLE solicitudes ADD COLUMN actualizadaEn INTEGER NOT NULL DEFAULT 0",
                    )
                    db.execSQL("UPDATE solicitudes SET actualizadaEn = creadaEn")
                    db.execSQL("ALTER TABLE solicitudes ADD COLUMN errorSincronizacion TEXT")
                    db.execSQL("ALTER TABLE solicitudes ADD COLUMN latitud REAL")
                    db.execSQL("ALTER TABLE solicitudes ADD COLUMN longitud REAL")
                }
            }
    }
}
