package cat.ruteta.phone.data.activities

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.fotos.cuerpo
import cat.ruteta.phone.data.fotos.llamar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cambiar el nombre de una actividad subida (RX-02) y borrarla (RX-07). Los errores llegan como
 * ErrorFotos, con el texto para mostrar, igual que en los puntos de interés.
 */
class ActivityEditRepository(context: Context) {
    private val appContext = context.applicationContext
    private val api by lazy { ActivityNetworkClient.create(SesionStore(appContext)) }

    /** Cambia el título y devuelve la actividad ya cambiada. */
    suspend fun rename(activityId: String, title: String): RemoteActivitySummary =
        llamar { api.renameActivity(activityId, ActivityTitleRequest(title.trim())).cuerpo() }

    /**
     * Borra la actividad en la API y, si se grabó en este móvil, también su copia local, para que
     * no quede nada de ella en el teléfono.
     */
    suspend fun delete(activityId: String) {
        llamar { api.deleteActivity(activityId).cuerpo() }
        withContext(Dispatchers.IO) {
            RutetaRoomDb.get(appContext).activityDao().deleteActivity(activityId)
        }
    }
}
