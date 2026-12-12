package cat.ruteta.phone.sync

import android.util.Log
import cat.ruteta.phone.data.ActivityDao
import cat.ruteta.phone.data.SyncStatus
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.fotos.PoiRepository
import cat.ruteta.phone.data.fotos.RemotePhoto
import cat.ruteta.phone.data.waypoints.PendingWaypointDao
import cat.ruteta.phone.data.waypoints.PendingWaypointEntity
import kotlinx.coroutines.CancellationException
import java.io.File

/**
 * Sube a la API los waypoints marcados durante la grabación (tabla pending_waypoints).
 *
 * Un waypoint solo se puede subir cuando su actividad ya está en el servidor (SYNCED). Para cada
 * uno: crea el punto de interés con su clientId (si se repite, la API no lo duplica), apunta el
 * id que devuelve la API, sube la foto si la hay y, al final, borra la fila y el JPEG local.
 * Si algo falla a medias, el siguiente intento sigue donde se quedó.
 */
internal class WaypointSyncQueue(
    private val activityDao: ActivityDao,
    private val dao: PendingWaypointDao,
    private val pois: PoiRepository,
    /** Se llama con cada foto subida, por ejemplo para ponerla de portada si no hay ninguna. */
    private val alSubirFoto: (PoiOwner, RemotePhoto) -> Unit = { _, _ -> },
) {
    /** Retorna true si queda algún waypoint por subir y hay que reintentarlo más tarde. */
    suspend fun uploadPending(): Boolean {
        var needsRetry = false
        for (waypoint in dao.getAll()) {
            val activity = activityDao.getActivity(waypoint.activityId)
            when (activity?.syncStatus) {
                // La actividad ya está en el servidor: se puede subir el waypoint.
                SyncStatus.SYNCED -> if (!upload(waypoint)) needsRetry = true
                // La actividad no se pudo subir nunca: el waypoint tampoco podrá. Se descarta.
                SyncStatus.FAILED -> discard(waypoint, "Activitat no pujada")
                // Esperando su subida: se reintenta junto con la cola de actividades.
                SyncStatus.PENDING, SyncStatus.SYNCING -> needsRetry = true
                // Aún se está grabando: al terminar se vuelve a programar la subida.
                else -> Unit
            }
        }
        return needsRetry
    }

    /** Sube un waypoint. Retorna false si hay que reintentarlo más tarde. */
    private suspend fun upload(waypoint: PendingWaypointEntity): Boolean = try {
        // 1. El punto de interés (solo si no se creó en un intento anterior).
        val poiId = waypoint.remotePoiId ?: pois.create(
            owner = PoiOwner.Activity(waypoint.activityId),
            name = waypoint.name,
            description = waypoint.description,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            clientId = waypoint.clientId,
        ).id.also { dao.setRemotePoiId(waypoint.clientId, it) }

        // 2. La foto, si la hay y el fichero sigue existiendo.
        val foto = waypoint.photoPath?.let(::File)?.takeIf { it.exists() }
        if (foto != null) {
            val subida = pois.uploadPhotoJpeg(poiId, foto.readBytes(), waypoint.photoClientId ?: waypoint.clientId)
            alSubirFoto(PoiOwner.Activity(waypoint.activityId), subida)
        }

        // 3. Todo subido: se limpia la cola.
        discard(waypoint, null)
        Log.i(TAG, "Waypoint ${waypoint.clientId} pujat (punt $poiId)")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: ErrorFotos) {
        if (esDefinitivo(e)) {
            // Datos no válidos o la actividad ya no existe: reintentar no lo arreglaría.
            discard(waypoint, e.codigo)
            true
        } else {
            dao.markFailed(waypoint.clientId, e.codigo ?: "HTTP ${e.estado}")
            false
        }
    } catch (e: Exception) {
        dao.markFailed(waypoint.clientId, e.javaClass.simpleName)
        false
    }

    /** Borra el waypoint de la cola y su foto local. reason solo sirve para el log. */
    private suspend fun discard(waypoint: PendingWaypointEntity, reason: String?) {
        waypoint.photoPath?.let { File(it).delete() }
        dao.delete(waypoint.clientId)
        if (reason != null) Log.w(TAG, "Waypoint ${waypoint.clientId} descartat: $reason")
    }

    /**
     * Errores que no se arreglan reintentando: datos no válidos (400), sin permiso (403), la
     * actividad ya no existe (404) o se ha llegado al límite de puntos o fotos. Sin conexión (0),
     * sesión caducada (401), demasiadas peticiones (429) o fallos del servidor (5xx) sí se reintentan.
     */
    private fun esDefinitivo(e: ErrorFotos): Boolean =
        e.estado == 400 || e.estado == 403 || e.estado == 404 || e.estado == 413 ||
            e.codigo == "LIMITE_ALCANZADO"

    private companion object {
        const val TAG = "RUTETA_SYNC"
    }
}
