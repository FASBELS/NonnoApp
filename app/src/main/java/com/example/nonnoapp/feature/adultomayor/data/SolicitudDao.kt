package com.example.nonnoapp.feature.adultomayor.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SolicitudDao {
    @Query("SELECT * FROM solicitudes WHERE propietarioId = :owner ORDER BY creadaEn DESC, id DESC")
    fun observar(owner: String): Flow<List<SolicitudEntity>>

    @Query("SELECT * FROM solicitudes WHERE operationId = :operationId LIMIT 1")
    suspend fun porOperacion(operationId: String): SolicitudEntity?

    @Query("SELECT * FROM solicitudes WHERE id = :id LIMIT 1")
    suspend fun porId(id: String): SolicitudEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(entity: SolicitudEntity): Long

    @Query("UPDATE solicitudes SET estadoServidor = :estado WHERE id = :id AND sincronizacion != 'EN_PROCESO' AND (estadoServidor IS NULL OR estadoServidor = 'PENDIENTE' OR estadoServidor = 'ACEPTADA')")
    suspend fun cancelar(id: String, estado: String = "CANCELADA"): Int

    @Query("UPDATE solicitudes SET estadoServidor = 'FINALIZADA' WHERE id = :id AND estadoServidor = 'ACEPTADA' AND origen = 'DEMO' AND sincronizacion = 'SIMULADA'")
    suspend fun finalizarDemo(id: String): Int

    @Query("UPDATE solicitudes SET estadoServidor = 'ACEPTADA', sincronizacion = 'SIMULADA' WHERE id = :id AND origen = 'DEMO' AND (estadoServidor IS NULL OR estadoServidor = 'PENDIENTE')")
    suspend fun aceptarDemo(id: String): Int

    @Query("DELETE FROM solicitudes WHERE origen = 'DEMO'")
    suspend fun borrarDemo()

    @Query("SELECT * FROM solicitudes WHERE propietarioId = :owner AND origen = 'LOCAL' AND serverId IS NULL AND estadoServidor IS NULL AND sincronizacion IN ('PENDIENTE_LOCAL','EN_PROCESO','ERROR_REINTENTABLE','REQUIERE_SESION') ORDER BY creadaEn LIMIT :limite")
    suspend fun pendientes(owner: String, limite: Int): List<SolicitudEntity>

    @Query("UPDATE solicitudes SET sincronizacion = 'EN_PROCESO', errorSincronizacion = NULL WHERE id = :id AND propietarioId = :owner AND origen = 'LOCAL' AND estadoServidor IS NULL AND serverId IS NULL AND sincronizacion IN ('PENDIENTE_LOCAL','EN_PROCESO','ERROR_REINTENTABLE','REQUIERE_SESION')")
    suspend fun reclamar(id: String, owner: String): Int

    @Query("UPDATE solicitudes SET audioRemotoId = :audioId WHERE id = :id AND propietarioId = :owner AND sincronizacion = 'EN_PROCESO'")
    suspend fun guardarAudioRemoto(id: String, owner: String, audioId: String)

    @Query("UPDATE solicitudes SET sincronizacion = :estado, errorSincronizacion = :error WHERE id = :id AND propietarioId = :owner AND sincronizacion = 'EN_PROCESO'")
    suspend fun errorSync(id: String, owner: String, estado: String, error: String)

    @Query("UPDATE solicitudes SET serverId = :serverId, estadoServidor = :estado, sincronizacion = :sync, actualizadaEn = :fecha, errorSincronizacion = NULL WHERE id = :id AND propietarioId = :owner AND (serverId IS NULL OR actualizadaEn <= :fecha) AND (estadoServidor IS NULL OR estadoServidor NOT IN ('FINALIZADA','CANCELADA') OR estadoServidor = :estado)")
    suspend fun confirmarRemota(id: String, owner: String, serverId: String, estado: String, sync: String, fecha: Long): Int

    @Query("UPDATE solicitudes SET audioArchivo = :archivo, audioDuracionMs = :duracion WHERE id = :id AND propietarioId = :owner")
    suspend fun audioLocal(id: String, owner: String, archivo: String, duracion: Long)
}
