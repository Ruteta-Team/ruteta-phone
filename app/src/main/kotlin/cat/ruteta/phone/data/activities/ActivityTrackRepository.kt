package cat.ruteta.phone.data.activities

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.fotos.cuerpo
import cat.ruteta.phone.data.fotos.llamar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Recorrido (puntos GPS) de una actividad, para volver a hacerla o publicarla como ruta.
 * Primero mira Room: si se grabó en este móvil, los puntos están ahí y no hace falta red.
 * Si no (grabada en otro móvil o en el reloj), los pide a GET /api/v1/activities/{id}.
 * Los fallos llegan como ErrorFotos, con el texto para mostrar.
 */
class ActivityTrackRepository(context: Context) {
    private val appContext = context.applicationContext
    private val api by lazy { ActivityNetworkClient.create(SesionStore(appContext)) }

    suspend fun puntos(activityId: String): List<PuntoActividad> =
        loadDetail(activityId, includeHeartRate = false).points

    /** Una sola petició recupera el traçat i el pols que falten a Room. */
    internal suspend fun loadDetail(
        activityId: String,
        includeHeartRate: Boolean = true,
    ): ActivityDetailData {
        val dao = RutetaRoomDb.get(appContext).activityDao()
        val points = withContext(Dispatchers.IO) {
            dao.getPoints(activityId).map {
                PuntoActividad(it.latitude, it.longitude, it.altitude, it.time, it.segmentIndex)
            }
        }
        val samples = if (includeHeartRate) try {
            dao.getHeartRateSamples(activityId).map { it.bpm }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("ActivityTrack", "No s'ha pogut llegir el pols de Room", e)
            emptyList()
        } else emptyList()
        if (points.isNotEmpty() && (!includeHeartRate || samples.isNotEmpty())) {
            return ActivityDetailData(points, samples)
        }
        val detail = try {
            llamar { api.getActivity(activityId).cuerpo() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!includeHeartRate) throw e
            android.util.Log.w("ActivityTrack", "No s'ha pogut carregar el detall remot", e)
            return ActivityDetailData(points, samples, mapFailed = points.isEmpty())
        }
        return ActivityDetailData(
            points = points.ifEmpty {
                detail.trackPoints.orEmpty().sortedBy { it.seq }.map {
                    PuntoActividad(it.latitude, it.longitude, it.altitude, it.time, it.segmentIndex)
                }
            },
            samples = samples.ifEmpty { detail.heartRateSamples.orEmpty().map { it.bpm } },
        )
    }
}

internal data class ActivityDetailData(
    val points: List<PuntoActividad>,
    val samples: List<Double>,
    val mapFailed: Boolean = false,
)
