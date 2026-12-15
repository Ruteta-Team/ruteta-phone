package cat.ruteta.phone.data.routing

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.sync.SyncScheduler
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * «Convertir en ruta»: guarda AL MOMENTO en el móvil la ruta hecha a partir de una actividad y la
 * deja en cola para subirla a Azure cuando haya conexión (RouteSyncQueue, desde SyncWorker).
 * No necesita red: la ruta aparece ya en Perfil > Rutes y se puede hacer con «Començar».
 */
class RutaConvertidaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db by lazy { RutetaRoomDb.get(appContext) }

    /**
     * Crea la ruta y devuelve su id local. Lanza ErrorFotos si la actividad no tiene recorrido.
     * Cada conversión tiene su propio UUID: convertir dos veces la misma actividad (p. ej. una
     * como senderismo y otra como caminar) da dos rutas.
     */
    suspend fun convertir(
        titulo: String,
        tipo: RoutingProfile,
        dificultad: DificultadRuta,
        puntos: List<PuntoActividad>,
        ascentMeters: Double,
        publica: Boolean = false,
    ): String {
        val clientId = UUID.randomUUID().toString()
        val convertida = RutaDesdeActividad.convertir(clientId, titulo, tipo, dificultad, puntos, ascentMeters, publica)
            ?: throw ErrorFotos(0, "SIN_RECORRIDO", "Aquesta activitat no té recorregut per fer-ne una ruta.")
        withContext(Dispatchers.IO) {
            // Primero la ruta y después la cola: si una subida en marcha leyese la cola entre las
            // dos, ya encontraría la ruta local (sin ella, la descartaría como borrada).
            db.savedRouteDao().insertRoute(convertida.ruta)
            db.pendingRouteDao().insert(
                PendingRouteEntity(
                    clientId = clientId,
                    localRouteId = convertida.ruta.id,
                    requestJson = Gson().toJson(convertida.peticion),
                    createdAt = convertida.ruta.createdAt,
                ),
            )
        }
        SyncScheduler.schedule(appContext)
        return convertida.ruta.id
    }
}
