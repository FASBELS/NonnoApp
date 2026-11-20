package com.example.nonnoapp.features.elder.data

import android.content.Context
import android.util.AtomicFile
import com.example.nonnoapp.core.maps.MapPoint
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class CasaGuardada(val punto: MapPoint, val referencia: String)

internal class CasaGuardadaStore(context: Context, usuarioId: String) {
    private val archivo =
        AtomicFile(File(context.noBackupFilesDir, "casa-${UUID.fromString(usuarioId)}.json"))

    suspend fun leer(): CasaGuardada? =
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(archivo.readFully().toString(Charsets.UTF_8))
                CasaGuardada(
                    MapPoint(json.getDouble("latitud"), json.getDouble("longitud")),
                    json.getString("referencia"),
                )
            } catch (_: FileNotFoundException) {
                null
            }
        }

    suspend fun guardar(casa: CasaGuardada) =
        withContext(Dispatchers.IO) {
            val contenido =
                JSONObject()
                    .put("latitud", casa.punto.latitude)
                    .put("longitud", casa.punto.longitude)
                    .put("referencia", casa.referencia)
                    .toString()
            val salida = archivo.startWrite()
            try {
                salida.write(contenido.toByteArray(Charsets.UTF_8))
                archivo.finishWrite(salida)
            } catch (e: Exception) {
                archivo.failWrite(salida)
                throw e
            }
        }
}
