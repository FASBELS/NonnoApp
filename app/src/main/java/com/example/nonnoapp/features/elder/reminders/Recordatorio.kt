package com.example.nonnoapp.features.elder.reminders

import android.content.Context
import androidx.room.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recordatorios", indices = [Index("propietarioId")])
data class Recordatorio(
    @PrimaryKey val id: String,
    val propietarioId: String,
    val titulo: String,
    val fechaLocal: String,
    val instante: Long,
    val avisado: Boolean = false,
) {
    fun puedeEditar(ahora: Long = System.currentTimeMillis()): Boolean = !avisado && instante > ahora
}

object RecordatorioValidator {
    fun validar(
        titulo: String,
        fecha: LocalDateTime,
        ahora: Long = System.currentTimeMillis(),
        zona: ZoneId = ZoneId.systemDefault(),
    ): String? =
        when {
            titulo.trim().isEmpty() -> "Escribe qué necesitas recordar."
            titulo.trim().length > 100 -> "Usa hasta 100 caracteres para el título."
            titulo.any { it.isISOControl() } -> "El título debe estar en una sola línea."
            zona.rules.getValidOffsets(fecha).isEmpty() ->
                "Esa hora no existe por el cambio de horario. Elige otra."
            fecha.atZone(zona).toInstant().toEpochMilli() <= ahora ->
                "Elige una fecha y hora futuras."
            else -> null
        }
}

fun Recordatorio.fechaLegible(): String =
    LocalDateTime.parse(fechaLocal)
        .format(
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, h:mm a", Locale.forLanguageTag("es-PE")),
        )

@Dao
interface RecordatorioDao {
    @Query("SELECT * FROM recordatorios WHERE propietarioId = :owner ORDER BY instante ASC")
    fun observar(owner: String): Flow<List<Recordatorio>>

    @Query("SELECT * FROM recordatorios WHERE propietarioId = :owner ORDER BY instante ASC")
    suspend fun todos(owner: String): List<Recordatorio>

    @Query("SELECT * FROM recordatorios WHERE id = :id AND propietarioId = :owner")
    suspend fun buscar(id: String, owner: String): Recordatorio?

    @Upsert suspend fun guardar(row: Recordatorio)

    @Query("DELETE FROM recordatorios WHERE id = :id AND propietarioId = :owner")
    suspend fun eliminar(id: String, owner: String)

    @Query(
        "UPDATE recordatorios SET avisado = 1 WHERE id = :id AND propietarioId = :owner AND instante = :instante AND instante <= :ahora AND avisado = 0",
    )
    suspend fun reclamar(id: String, owner: String, instante: Long, ahora: Long): Int
}

@Database(entities = [Recordatorio::class], version = 1, exportSchema = true)
abstract class AgendaDatabase : RoomDatabase() {
    abstract fun recordatorios(): RecordatorioDao

    companion object {
        @Volatile private var instance: AgendaDatabase? = null

        fun obtener(context: Context): AgendaDatabase =
            instance
                ?: synchronized(this) {
                    instance
                        ?: Room.databaseBuilder(
                                context.applicationContext,
                                AgendaDatabase::class.java,
                                "nonno_agenda.db",
                            )
                            .build()
                            .also { instance = it }
                }
    }
}
