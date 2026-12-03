package cat.ruteta.phone.routes

import cat.ruteta.phone.ui.screens.UserRouteItem
import cat.ruteta.phone.ui.util.Fmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
)

/**
 * Ruta que el usuario ha "marcado para realizar". Es un singleton (igual que GpsTrackingManager)
 * para que Buscar/Perfil la marquen y Mapas/Grabar la dibujen sin tocar MainScaffold.
 */
object RouteSelectionManager {
    private val _selected = MutableStateFlow<RouteDetail?>(null)
    val selected: StateFlow<RouteDetail?> = _selected.asStateFlow()

    fun select(route: RouteDetail) {
        _selected.value = route
    }

    fun clear() {
        _selected.value = null
    }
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
    return RouteDetail(
        id = id,
        title = title,
        distance = distance,
        elevation = elevation,
        duration = duration,
        difficulty = difficulty,
        description = "Ruta circular de dificultad ${difficulty.lowercase()}. " +
            "Descripción de ejemplo: aquí irá el texto que escriba el autor de la ruta.",
        points = sampleLoop(SAMPLE_CENTERS[id] ?: DEFAULT_CENTER, km),
        elevationProfile = sampleProfile(gain),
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

private fun sampleProfile(gainMeters: Int, n: Int = 48): List<Float> =
    (0 until n).map { i ->
        val x = i / (n - 1f)
        40f + gainMeters * (0.5f + 0.5f * sin(2 * PI.toFloat() * x * 1.5f - PI.toFloat() / 2))
    }
