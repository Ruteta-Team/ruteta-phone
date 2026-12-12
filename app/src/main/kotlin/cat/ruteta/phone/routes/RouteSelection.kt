package cat.ruteta.phone.routes

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.ui.screens.UserRouteItem
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class LatLng(val lat: Double, val lng: Double)

/** Todo lo que necesita la pantalla de ruta y el mapa para dibujarla. */
data class RouteDetail(
    val id: String,
    val title: String,
    val distance: String,
    val elevation: String,
    val duration: String,
    val difficulty: String,
    val description: String,
    val points: List<LatLng>,
    /** Altitud (metros) a lo largo del recorrido, para el perfil de elevación. */
    val elevationProfile: List<Float>,
    val isPublic: Boolean = false,
    val isMine: Boolean = true,
    val distanceMeters: Double? = null,
    val ascentMeters: Double? = null,
    val estimatedDurationSeconds: Long? = null,
    val sourceEntity: SavedRouteEntity? = null,
)

/**
 * Ruta que el usuario ha "marcado para realizar". Es un singleton (igual que GpsTrackingManager)
 * para que Buscar/Perfil la marquen y Mapas/Grabar la dibujen sin tocar MainScaffold.
 * Incluye persistencia local en Room y SesionStore para mantenerse disponible offline.
 */
object RouteSelectionManager {
    private val _selected = MutableStateFlow<RouteDetail?>(null)
    val selected: StateFlow<RouteDetail?> = _selected.asStateFlow()

    fun select(route: RouteDetail, context: Context? = null) {
        _selected.value = route
        if (context != null) {
            val sesion = SesionStore(context)
            sesion.guardarRutaSeleccionadaId(route.id)
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val db = RutetaRoomDb.get(appContext)
                    db.savedRouteDao().insertRoute(route.toEntity())
                }
            }
        }
    }

    fun clear(context: Context? = null) {
        _selected.value = null
        if (context != null) {
            val sesion = SesionStore(context)
            sesion.guardarRutaSeleccionadaId(null)
        }
    }

    suspend fun restore(context: Context): RouteDetail? = withContext(Dispatchers.IO) {
        val sesion = SesionStore(context)
        val selectedId = sesion.rutaSeleccionadaId() ?: return@withContext null
        val db = RutetaRoomDb.get(context)
        val entity = db.savedRouteDao().getRoute(selectedId) ?: return@withContext null
        val detail = entity.toRouteDetail()
        _selected.value = detail
        detail
    }
}

fun RouteDetail.toEntity(profile: String = sourceEntity?.profile ?: "foot-walking"): SavedRouteEntity {
    sourceEntity?.let { original ->
        return original.copy(id = id, title = title,
            description = if (description == original.description.orEmpty()) original.description else description,
            isPublic = isPublic, isMine = isMine, profile = profile)
    }
    val gson = Gson()
    val distanceMeters = requireNotNull(distanceMeters) { "Falta la distància numèrica de la ruta" }
    val ascentMeters = requireNotNull(ascentMeters) { "Falta el desnivell numèric de la ruta" }
    val durationSeconds = requireNotNull(estimatedDurationSeconds) { "Falta la durada numèrica de la ruta" }
    val coords = points.mapIndexed { index, point ->
        val altitude = elevationProfile.takeIf { it.size == points.size }?.get(index)?.takeIf { it.isFinite() }
        if (altitude != null) listOf(point.lng, point.lat, altitude.toDouble()) else listOf(point.lng, point.lat)
    }
    val geoJsonMap = mapOf(
        "type" to "Feature",
        "geometry" to mapOf(
            "type" to "LineString",
            "coordinates" to coords
        ),
        "properties" to mapOf(
            "title" to title,
            "distanceMeters" to distanceMeters,
            "ascentMeters" to ascentMeters
        )
    )
    val geoJsonString = gson.toJson(geoJsonMap)
    val elevationJson = gson.toJson(elevationProfile)
    val waypointsJson = gson.toJson(points)

    return SavedRouteEntity(
        id = id,
        title = title,
        description = description,
        distanceMeters = distanceMeters,
        ascentMeters = ascentMeters,
        estimatedDurationSeconds = durationSeconds,
        difficulty = difficulty,
        profile = profile,
        geoJsonGeometry = geoJsonString,
        elevationProfileJson = elevationJson,
        waypointsJson = waypointsJson,
        isDownloadedOffline = true,
        isPublic = isPublic,
        isMine = isMine
    )
}

fun SavedRouteEntity.toRouteDetail(): RouteDetail {
    val gson = Gson()
    val pointsList = runCatching {
        val geoJson = JsonParser.parseString(geoJsonGeometry).asJsonObject
        val geometry = geoJson.getAsJsonObject("geometry")
        val coordsArray = geometry.getAsJsonArray("coordinates")
        coordsArray.map { ptElement ->
            val arr = ptElement.asJsonArray
            LatLng(arr[1].asDouble, arr[0].asDouble)
        }
    }.getOrElse {
        runCatching {
            if (waypointsJson.isNullOrBlank()) emptyList()
            else {
                val listType = object : TypeToken<List<LatLng>>() {}.type
                gson.fromJson<List<LatLng>>(waypointsJson, listType) ?: emptyList()
            }
        }.getOrDefault(emptyList())
    }

    // Only altitudes attached to actual geometry are trusted. Legacy profile JSON may be synthetic.
    val elevProfile = runCatching {
        val coords = JsonParser.parseString(geoJsonGeometry).asJsonObject
            .getAsJsonObject("geometry").getAsJsonArray("coordinates")
        val values = coords.map { it.asJsonArray.toList().getOrNull(2)?.asFloat }
        if (values.size >= 2 && values.all { it != null && it.isFinite() }) values.filterNotNull() else emptyList()
    }.getOrDefault(emptyList())

    val distKm = distanceMeters / 1000.0
    val distStr = if (distKm >= 1.0) String.format(Locale.ROOT, "%.1f km", distKm) else "${distanceMeters.toInt()} m"
    val elevStr = "${ascentMeters.toInt()} m"

    return RouteDetail(
        id = id,
        title = title,
        distance = distStr,
        elevation = elevStr,
        duration = if (estimatedDurationSeconds > 0) "${estimatedDurationSeconds / 3600}h ${(estimatedDurationSeconds % 3600) / 60}m" else "No disponible",
        difficulty = difficulty,
        description = description ?: "",
        points = pointsList,
        elevationProfile = elevProfile,
        isPublic = isPublic,
        isMine = isMine,
        distanceMeters = distanceMeters,
        ascentMeters = ascentMeters,
        estimatedDurationSeconds = estimatedDurationSeconds,
        sourceEntity = this,
    )
}

/** Converts only available route data; missing geometry remains empty. */
fun UserRouteItem.toDetail(): RouteDetail = originalDetail ?: RouteDetail(
    id = id,
    title = title,
    distance = distance,
    elevation = elevation,
    duration = duration,
    difficulty = difficulty,
    description = "",
    points = points,
    elevationProfile = emptyList(),
    isPublic = isPublic,
    isMine = isMine,
)
