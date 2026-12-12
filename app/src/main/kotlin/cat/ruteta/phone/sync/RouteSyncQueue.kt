package cat.ruteta.phone.sync

import android.util.Log
import cat.ruteta.phone.data.SavedRouteDao
import cat.ruteta.phone.data.routing.PendingRouteDao
import cat.ruteta.phone.data.routing.PendingRouteEntity
import cat.ruteta.phone.data.routing.RemoteSavedRoute
import cat.ruteta.phone.data.routing.RouteUploadRequest
import cat.ruteta.phone.data.routing.toSavedEntity
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

/**
 * Sube a la API las rutas convertidas desde una actividad (tabla pending_routes).
 *
 * Para cada una hace POST /api/v1/routes con su clientId (si se repite, la API devuelve la misma
 * ruta y no crea otra). Cuando la API la confirma, la ruta local («local_<clientId>») se sustituye
 * por la del servidor («remote_<id>»), así que en Perfil > Rutes no sale dos veces.
 *
 * - Sin conexión, sesión caducada (401), 408, 429 o fallos del servidor (5xx): se reintenta.
 * - Cualquier otro error (400 datos no válidos, 403, 404, 409...): reintentar no lo arreglaría.
 *   Se marca como fallida y la ruta sigue en el móvil, donde se puede hacer igualmente.
 * - Si el usuario ha borrado la ruta local antes de subirla, se descarta sin subir.
 */
internal class RouteSyncQueue(
    private val pendingDao: PendingRouteDao,
    private val savedDao: SavedRouteDao,
    private val upload: suspend (RouteUploadRequest) -> Response<RemoteSavedRoute>,
    /** Se llama al sustituir la ruta local por la del servidor (p. ej. para la ruta marcada). */
    private val alSustituir: (localId: String, remoteId: String) -> Unit = { _, _ -> },
) {
    private val gson = Gson()

    /** Retorna true si queda alguna ruta por subir y hay que reintentarlo más tarde. */
    suspend fun uploadPending(): Boolean {
        var needsRetry = false
        for (pending in pendingDao.getPending()) {
            if (!uploadOne(pending)) needsRetry = true
        }
        return needsRetry
    }

    /** Sube una ruta. Retorna false si hay que reintentarlo más tarde. */
    private suspend fun uploadOne(pending: PendingRouteEntity): Boolean {
        if (savedDao.getRoute(pending.localRouteId) == null) {
            pendingDao.delete(pending.clientId)
            log("Ruta ${pending.clientId} esborrada abans de pujar-la")
            return true
        }
        return try {
            val request = gson.fromJson(pending.requestJson, RouteUploadRequest::class.java)
            val response = upload(request)
            val status = response.code()
            val body = response.body()
            response.errorBody()?.close()
            when {
                status in 200..201 && body != null -> {
                    val remote = body.toSavedEntity()
                    savedDao.insertRoute(remote)
                    savedDao.deleteRoute(pending.localRouteId)
                    pendingDao.delete(pending.clientId)
                    alSustituir(pending.localRouteId, remote.id)
                    log("Ruta ${pending.clientId} pujada com a ${remote.id}")
                    true
                }
                esReintentable(status) -> {
                    pendingDao.markAttempt(pending.clientId, "HTTP $status")
                    false
                }
                else -> {
                    pendingDao.markFailed(pending.clientId, "HTTP $status")
                    log("Ruta ${pending.clientId} rebutjada: HTTP $status")
                    true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            pendingDao.markAttempt(pending.clientId, e.javaClass.simpleName)
            false
        } catch (e: Exception) {
            // Respuesta inesperada (p. ej. sin trazado): se reintenta más tarde.
            pendingDao.markAttempt(pending.clientId, e.javaClass.simpleName)
            false
        }
    }

    /** Log de Android; en los tests de JVM no existe y se ignora. */
    private fun log(mensaje: String) {
        runCatching { Log.i(TAG, mensaje) }
    }

    private fun esReintentable(status: Int): Boolean =
        status == 401 || status == 408 || status == 429 || status in 500..599 || status in 200..299

    private companion object {
        const val TAG = "RUTETA_SYNC"
    }
}
