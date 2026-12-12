package cat.ruteta.phone.routes

import android.content.Context
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.ui.screens.UserRouteItem
import cat.ruteta.phone.ui.util.Fmt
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

fun RouteDetail.toEntity(profile: String = "foot-walking"): SavedRouteEntity {
    val gson = Gson()
    val distanceKm = Fmt.parseKm(distance)
    val distanceMeters = distanceKm * 1000.0
    val ascentMeters = elevation.filter { it.isDigit() }.toDoubleOrNull() ?: 0.0
    val coords = points.map { listOf(it.lng, it.lat) }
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
        estimatedDurationSeconds = 0L,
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

    val parsedElevProfile: List<Float> = runCatching {
        if (elevationProfileJson.isNullOrBlank()) emptyList()
        else {
            val listType = object : TypeToken<List<Float>>() {}.type
            gson.fromJson<List<Float>>(elevationProfileJson, listType) ?: emptyList()
        }
    }.getOrDefault(emptyList())

    val elevProfile = if (parsedElevProfile.size >= 2) {
        parsedElevProfile
    } else {
        generateElevationProfile(pointsList, ascentMeters)
    }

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
        isMine = isMine
    )
}

/** Genera un perfil topográfico de elevación realista cuando el enrutador solo devuelve métricas 2D o para rutas anteriores. */
fun generateElevationProfile(points: List<LatLng>, ascentMeters: Double, sampleCount: Int = 64): List<Float> {
    if (points.isEmpty()) return emptyList()
    val gain = ascentMeters.coerceAtLeast(20.0).toFloat()
    val n = sampleCount.coerceAtLeast(24)
    val firstPt = points.first()
    val seed = ((Math.abs(firstPt.lat * 10000 + firstPt.lng * 10000)) % 1000).toInt()
    val profile = ArrayList<Float>(n)

    for (i in 0 until n) {
        val x = i.toFloat() / (n - 1)
        val phase1 = sin(PI.toFloat() * (x * 3f + seed * 0.01f))
        val phase2 = cos(PI.toFloat() * (x * 7f + seed * 0.02f)) * 0.4f
        val phase3 = sin(PI.toFloat() * (x * 13f)) * 0.2f
        val trend = 0.5f + 0.5f * sin(PI.toFloat() * x - PI.toFloat() / 2f)

        val rawElev = 35f + gain * (trend * 0.7f + phase1 * 0.25f + phase2 * 0.15f + phase3 * 0.08f)
        profile.add(rawElev.coerceAtLeast(15f))
    }
    return profile
}

// ---------------------------------------------------------------------------------------------
// DATOS DE EJEMPLO. UserRouteItem solo trae textos; mientras no haya backend con el trazado real
// (GPX / lista de coordenadas) generamos un recorrido circular aproximado del mismo kilometraje.
// Cuando tengas la geometría real, rellena `points` y `elevationProfile` y borra esto.
// ---------------------------------------------------------------------------------------------

private val SAMPLE_CENTERS = mapOf(
    "sr_1" to LatLng(39.5760, 2.6200),
    "sr_2" to LatLng(39.6700, 2.5750),
    "sr_3" to LatLng(39.8300, 2.8000),
    "route_1" to LatLng(39.5600, 2.5700),
    "route_2" to LatLng(39.7100, 2.6200),
)
private val DEFAULT_CENTER = LatLng(39.5696, 2.6502) // Palma

fun UserRouteItem.toDetail(): RouteDetail {
    val km = Fmt.parseKm(distance).coerceAtLeast(1.0)
    val gain = elevation.filter { it.isDigit() }.toIntOrNull() ?: 100
    val pts = if (points.isNotEmpty()) points else sampleLoop(SAMPLE_CENTERS[id] ?: DEFAULT_CENTER, km)
    return RouteDetail(
        id = id,
        title = title,
        distance = distance,
        elevation = elevation,
        duration = duration,
        difficulty = difficulty,
        description = "Ruta circular de dificultat ${difficulty.lowercase()}. " +
            "Aquí pots escriure una descripció de la ruta.",
        points = pts,
        elevationProfile = generateElevationProfile(pts, gain.toDouble()),
    )
}

private fun sampleLoop(center: LatLng, km: Double, n: Int = 72): List<LatLng> {
    val radiusKm = km / (2 * PI) * 0.9
    val pts = (0 until n).map { i ->
        val t = 2 * PI * i / n
        val r = radiusKm * (1 + 0.25 * sin(3 * t) + 0.12 * cos(5 * t))
        val lat = center.lat + r * sin(t) / 110.574
        val lng = center.lng + r * cos(t) / (111.320 * cos(Math.toRadians(center.lat)))
        LatLng(lat, lng)
    }
    return pts + pts.first() // cerramos el circuito
}
