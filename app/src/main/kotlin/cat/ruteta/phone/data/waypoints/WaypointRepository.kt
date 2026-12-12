package cat.ruteta.phone.data.waypoints

import android.content.Context
import android.net.Uri
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.fotos.PreparadorFotos
import cat.ruteta.phone.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Waypoints marcados durante la grabación, como en Wikiloc: se guardan en el móvil con la
 * posición del momento y se suben solos cuando la actividad ya está en el servidor.
 *
 * Funciona igual para cualquier tipo de actividad (correr, caminar, ciclismo), porque solo
 * depende del id de la actividad que se está grabando.
 */
class WaypointRepository(private val context: Context) {
    private val dao = RutetaRoomDb.get(context).pendingWaypointDao()

    /**
     * Guarda un waypoint nuevo en la cola local.
     *
     * Si hay foto, se prepara ahora (girada, reducida y en JPEG) y se copia a la memoria interna
     * de la app: la foto de la cámara es un fichero temporal que se borra, y la de la galería
     * podría dejar de estar accesible cuando se suba más tarde.
     */
    suspend fun add(
        activityId: String,
        name: String,
        description: String?,
        latitude: Double,
        longitude: Double,
        photo: Uri?,
    ) {
        val clientId = UUID.randomUUID().toString()
        val photoPath = photo?.let { guardarFoto(clientId, it) }
        dao.insert(
            PendingWaypointEntity(
                clientId = clientId,
                activityId = activityId,
                name = name.trim(),
                description = description?.trim()?.ifBlank { null },
                latitude = latitude,
                longitude = longitude,
                createdAt = System.currentTimeMillis(),
                photoPath = photoPath,
                photoClientId = photoPath?.let { UUID.randomUUID().toString() },
            ),
        )
        // Si la actividad ya estaba subida (por ejemplo, se marca justo al acabar), se intenta ya.
        SyncScheduler.schedule(context)
    }

    /** Número de waypoints marcados en la actividad, para mostrarlo en la pantalla de grabación. */
    fun observeCount(activityId: String): Flow<Int> = dao.observeCount(activityId)

    /** Waypoints de la actividad que se está grabando, para marcarlos en el mapa en vivo. */
    fun observeForActivity(activityId: String): Flow<List<PendingWaypointEntity>> =
        dao.observeForActivity(activityId)

    /**
     * Borra las fotos que ya no son de ningún waypoint pendiente: al descartar una grabación, Room
     * borra sus filas, pero no los ficheros. Las de menos de una hora se respetan, porque la foto
     * se escribe un momento antes que su fila.
     */
    suspend fun limpiarFotosSueltas() = withContext(Dispatchers.IO) {
        val enUso = dao.getAll().mapNotNull { it.photoPath }.toSet()
        val limite = System.currentTimeMillis() - 60 * 60 * 1000L
        File(context.filesDir, CARPETA).listFiles().orEmpty()
            .filter { it.absolutePath !in enUso && it.lastModified() < limite }
            .forEach { it.delete() }
    }

    /** Escribe el JPEG preparado en files/waypoints/<clientId>.jpg y devuelve su ruta. */
    private suspend fun guardarFoto(clientId: String, uri: Uri): String {
        val jpeg = PreparadorFotos.prepararJpeg(context, uri)
        return withContext(Dispatchers.IO) {
            val carpeta = File(context.filesDir, CARPETA).apply { mkdirs() }
            File(carpeta, "$clientId.jpg").apply { writeBytes(jpeg) }.absolutePath
        }
    }

    companion object {
        /** Carpeta de la memoria interna donde esperan las fotos hasta que se suben. */
        const val CARPETA = "waypoints"
    }
}
