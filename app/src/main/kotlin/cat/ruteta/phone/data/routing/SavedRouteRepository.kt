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

/**
 * Repositorio local para el almacenamiento, consulta y persistencia offline de rutas en Room.
 * Permite consultar y visualizar trazados sin cobertura y gestionar la restauración de la ruta activa.
 */
class SavedRouteRepository(
    private val dao: SavedRouteDao,
    private val sesionStore: SesionStore,
) {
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
