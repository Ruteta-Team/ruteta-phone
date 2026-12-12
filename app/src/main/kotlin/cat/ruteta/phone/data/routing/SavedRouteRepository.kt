package cat.ruteta.phone.data.routing

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SavedRouteDao
import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.routes.toEntity
import cat.ruteta.phone.routes.toRouteDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.fotos.Portadas
import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.fotos.cuerpo
import cat.ruteta.phone.data.fotos.llamar

/**
 * Repositorio local para el almacenamiento, consulta y persistencia offline de rutas en Room.
 * Permite consultar y visualizar trazados sin cobertura y gestionar la restauración de la ruta activa.
 */
class SavedRouteRepository(
    private val dao: SavedRouteDao,
    private val sesionStore: SesionStore,
) {
    /** Uploads a local route with a stable clientId, then caches the server detail. */
    suspend fun uploadRoute(route: SavedRouteEntity, roundTrip: Boolean = false): SavedRouteEntity {
        val remote = RouteNetworkClient.create(sesionStore)
            .uploadRoute(route.uploadRequest(roundTrip)).requireRouteBody().toSavedEntity()
        saveRoute(remote)
        return remote
    }

    /**
     * Guarda el recorrido de una actividad como ruta del usuario (POST /api/v1/routes) y la deja
     * en Room, así que aparece en Perfil > Rutes y se puede hacer con «Començar».
     * El clientId es el id de la actividad: repetirlo no crea otra ruta, devuelve la misma.
     * Los fallos llegan como ErrorFotos con el texto para mostrar (sin red, trazado no válido...).
     */
    suspend fun routeFromActivity(
        activityId: String,
        title: String,
        points: List<PuntoActividad>,
        ascentMeters: Double,
        activeDurationSeconds: Long,
        isPublic: Boolean = false,
    ): SavedRouteEntity {
        val request = ActividadComoRuta.peticion(activityId, title, points, ascentMeters, activeDurationSeconds, isPublic)
            ?: throw ErrorFotos(0, "SIN_RECORRIDO", "Aquesta activitat no té recorregut per fer-ne una ruta.")
        val remote = llamar { RouteNetworkClient.create(sesionStore).uploadRoute(request).cuerpo() }
        val route = remote.toSavedEntity()
        saveRoute(route)
        return route
    }

    /** Fetches the authenticated user's list and downloads each complete route for offline use. */
    suspend fun downloadRoutes() {
        val api = RouteNetworkClient.create(sesionStore)
        val routes = api.getRoutes().requireRouteBody()
        for (route in routes) {
            downloadRoute(route.id)
        }
    }

    suspend fun downloadRoute(id: Long): SavedRouteEntity {
        val remote = RouteNetworkClient.create(sesionStore).getRoute(id).requireRouteBody()
        // Si el servidor ya devuelve la portada, se guarda para mostrarla en la tarjeta.
        Portadas.desdeServidor(PoiOwner.Route(remote.id), remote.coverPhotoUrl)
        val route = remote.toSavedEntity()
        saveRoute(route)
        return route
    }

    suspend fun saveRoute(route: SavedRouteEntity) = withContext(Dispatchers.IO) {
        dao.insertRoute(route)
    }

    suspend fun saveRouteDetail(detail: RouteDetail) = withContext(Dispatchers.IO) {
        dao.insertRoute(detail.toEntity())
    }

    suspend fun getRoute(id: String): SavedRouteEntity? = withContext(Dispatchers.IO) {
        dao.getRoute(id)
    }

    suspend fun getRouteDetail(id: String): RouteDetail? = withContext(Dispatchers.IO) {
        dao.getRoute(id)?.toRouteDetail()
    }

    fun observeAllRoutes(): Flow<List<SavedRouteEntity>> = dao.observeAllRoutes()

    fun observeAllRouteDetails(): Flow<List<RouteDetail>> =
        dao.observeAllRoutes().map { list -> list.map { it.toRouteDetail() } }

    suspend fun getAllRoutes(): List<SavedRouteEntity> = withContext(Dispatchers.IO) {
        dao.getAllRoutes()
    }

    suspend fun deleteRoute(id: String) = withContext(Dispatchers.IO) {
        dao.deleteRoute(id)
        if (getSelectedRouteId() == id) {
            clearSelectedRoute()
        }
    }

    fun setSelectedRouteId(id: String?) {
        sesionStore.guardarRutaSeleccionadaId(id)
    }

    fun getSelectedRouteId(): String? = sesionStore.rutaSeleccionadaId()

    fun clearSelectedRoute() {
        sesionStore.guardarRutaSeleccionadaId(null)
        RouteSelectionManager.clear()
    }

    suspend fun restoreSelectedRoute(): RouteDetail? = withContext(Dispatchers.IO) {
        val selectedId = getSelectedRouteId() ?: return@withContext null
        val entity = dao.getRoute(selectedId) ?: return@withContext null
        val detail = entity.toRouteDetail()
        RouteSelectionManager.select(detail)
        detail
    }

    companion object {
        fun create(context: Context): SavedRouteRepository {
            val db = RutetaRoomDb.get(context)
            val sesion = SesionStore(context)
            return SavedRouteRepository(db.savedRouteDao(), sesion)
        }
    }
}
