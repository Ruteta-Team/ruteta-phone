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

    suspend fun puntos(activityId: String): List<PuntoActividad> {
        val locales = withContext(Dispatchers.IO) {
            RutetaRoomDb.get(appContext).activityDao().getPoints(activityId)
        }
        if (locales.isNotEmpty()) {
            return locales.map { PuntoActividad(it.latitude, it.longitude, it.altitude, it.time, it.segmentIndex) }
        }
        val detalle = llamar { api.getActivity(activityId).cuerpo() }
        return detalle.trackPoints
            .sortedBy { it.seq }
            .map { PuntoActividad(it.latitude, it.longitude, it.altitude, it.time, it.segmentIndex) }
    }
}
