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

/**
 * Repositorio local para el almacenamiento, consulta y persistencia offline de rutas en Room.
 * Permite consultar y visualizar trazados sin cobertura y gestionar la restauración de la ruta activa.
 */
class SavedRouteRepository(
    private val dao: SavedRouteDao,
    private val sesionStore: SesionStore,
) {
    /** Uploads a local route with a stable clientId, then caches the server detail. */
    suspend fun uploadRoute(route: SavedRouteEntity, roundTrip: Boolean = false, isPublic: Boolean = false): SavedRouteEntity {
        val remote = RouteNetworkClient.create(sesionStore)
            .uploadRoute(route.uploadRequest(roundTrip).copy(isPublic = isPublic)).requireRouteBody().toSavedEntity()
        saveRoute(remote)
        return remote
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

    /** Las rutas del usuario. Las públicas de otros que ha seguido también están en Room, pero no salen aquí. */
    fun observeMyRouteDetails(): Flow<List<RouteDetail>> =
        dao.observeAllRoutes().map { list -> list.filter { it.isMine }.map { it.toRouteDetail() } }

    /** Rutas públicas. Con ubicación, de más cerca a más lejos; sin ella, de la más nueva a la más antigua. */
    suspend fun searchPublicRoutes(query: String, location: cat.ruteta.phone.routes.LatLng?): List<PublicRoute> =
        RouteNetworkClient.create(sesionStore)
            .getPublicRoutes(query.trim().ifEmpty { null }, location?.lat, location?.lng)
            .requireRouteBody()

    /** Una ruta completa para enseñarla. No la guarda en Room: eso solo pasa si se inicia. */
    suspend fun getRemoteRouteDetail(id: Long): RouteDetail {
        val remote = RouteNetworkClient.create(sesionStore).getRoute(id).requireRouteBody()
        Portadas.desdeServidor(PoiOwner.Route(remote.id), remote.coverPhotoUrl)
        return remote.toSavedEntity().toRouteDetail()
    }

    /** Al cerrar sesión: las rutas de una cuenta no se pueden quedar a la vista de la siguiente. */
    suspend fun clearLocalRoutes() = withContext(Dispatchers.IO) {
        clearSelectedRoute()
        dao.deleteAllRoutes()
    }

    suspend fun getAllRoutes(): List<SavedRouteEntity> = withContext(Dispatchers.IO) {
        dao.getAllRoutes()
    }

    suspend fun deleteRoute(id: String) = withContext(Dispatchers.IO) {
        PoiOwner.forRouteId(id)?.let { owner ->
            runCatching {
                val response = RouteNetworkClient.create(sesionStore).deleteRoute(owner.remoteId)
                if (!response.isSuccessful && response.code() != 404) {
                    throw retrofit2.HttpException(response)
                }
            }
        }
        dao.deleteRoute(id)
        if (getSelectedRouteId() == id) {
            clearSelectedRoute()
        }
    }

    /**
     * Cambia el nombre de una ruta propia. Si está en el servidor («remote_<id>»), primero con
     * PATCH /api/v1/routes/{id}; si solo está en el móvil, solo en Room. Devuelve el nombre guardado.
     */
    suspend fun renameRoute(id: String, title: String): String = withContext(Dispatchers.IO) {
        val nombre = normalizarNombreRuta(title)
        val owner = PoiOwner.forRouteId(id)
        val guardado = if (owner != null) {
            RouteNetworkClient.create(sesionStore)
                .renameRoute(owner.remoteId, RouteTitleRequest(nombre)).requireRouteBody().title
        } else {
            nombre
        }
        dao.updateRouteTitle(id, guardado)
        guardado
    }

    suspend fun setRoutePublicStatus(id: String, isPublic: Boolean): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val owner = PoiOwner.forRouteId(id)
        if (owner != null) {
            val remote = RouteNetworkClient.create(sesionStore)
                .updateRoute(owner.remoteId, RouteVisibilityRequest(isPublic)).requireRouteBody()
            dao.updateRoutePublicStatus(id, remote.isPublic, now)
            remote.isPublic
        } else {
            val route = dao.getRoute(id) ?: throw IllegalArgumentException("Ruta no trobada")
            if (isPublic) {
                val remoteEntity = RouteNetworkClient.create(sesionStore)
                    .uploadRoute(route.uploadRequest(roundTrip = false).copy(isPublic = true))
                    .requireRouteBody().toSavedEntity()
                dao.insertRoute(remoteEntity)
                if (remoteEntity.id != id) {
                    if (getSelectedRouteId() == id) {
                        setSelectedRouteId(remoteEntity.id)
                        RouteSelectionManager.select(remoteEntity.toRouteDetail())
                    }
                    dao.deleteRoute(id)
                }
                remoteEntity.isPublic
            } else {
                dao.updateRoutePublicStatus(id, false, now)
                false
            }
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

/** Limpia el nombre de una ruta: sin espacios a los lados y como máximo 100 caracteres (límite de la API). */
internal fun normalizarNombreRuta(title: String): String {
    val nombre = title.trim().replace(Regex("\\s+"), " ").take(100).trim()
    require(nombre.isNotEmpty()) { "El nom no pot estar buit" }
    return nombre
}
