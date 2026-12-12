package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.activities.RecorridoActividad
import com.google.gson.Gson
import kotlin.math.roundToLong

/** Dificultad de una ruta: valor de la API (POST /api/v1/routes) y texto que se muestra. */
enum class DificultadRuta(val apiValue: String, val label: String) {
    FACIL("FACIL", "Fàcil"),
    MODERADA("MODERADA", "Moderada"),
    DIFICIL("DIFICIL", "Difícil"),
}

/** Ruta convertida: la fila de Room que se ve al momento y la petición que se subirá. */
data class RutaConvertida(
    val ruta: SavedRouteEntity,
    val peticion: RouteUploadRequest,
)

/**
 * «Convertir en ruta»: convierte el recorrido de una actividad (p. ej. una carrera) en una ruta
 * de senderismo o de caminar. Una actividad es lo que se hizo; una ruta es un camino para hacer.
 * Por eso aquí se elige el tipo y la dificultad, y el tiempo estimado se calcula para ir a pie
 * (no es el tiempo que se tardó corriendo).
 *
 * No usa Android ni la red, así que se prueba con tests normales (RutaDesdeActividadTest).
 * Límites del contrato (metodos_api.md de ruteta-back, apartado 11): trazado de 2 a 25 000 puntos,
 * de 2 a 50 waypoints, perfil "foot-walking" o "foot-hiking" y título de 100 caracteres como máximo.
 */
object RutaDesdeActividad {
    const val MAX_WAYPOINTS = 50
    const val MAX_TITULO = 100

    /** Prefijo del id local de las rutas convertidas que aún no están en el servidor. */
    const val PREFIJO_LOCAL = "local_"

    /** Ritmo a pie para el tiempo estimado (regla de Naismith): 5 km/h y 1 h más cada 600 m de subida. */
    private const val METROS_POR_HORA = 5_000.0
    private const val SUBIDA_POR_HORA = 600.0

    /** Tiempo estimado a pie, en segundos, según la regla de Naismith. */
    fun tiempoEstimado(distanceMeters: Double, ascentMeters: Double): Long =
        ((distanceMeters / METROS_POR_HORA + ascentMeters.coerceAtLeast(0.0) / SUBIDA_POR_HORA) * 3600).roundToLong()

    /**
     * Monta la ruta. Devuelve null si, después de limpiar, no quedan al menos dos puntos distintos.
     *
     * @param clientId UUID nuevo de esta conversión. Es el id local («local_<clientId>») y el
     *   clientId de la subida, así que los reintentos no duplican la ruta en el servidor.
     * @param ascentMeters desnivel positivo de la actividad, calculado por el servidor.
     * @param publica si la ruta se publica al subirla (selector «Visibilitat», Privada por defecto).
     */
    fun convertir(
        clientId: String,
        titulo: String,
        tipo: RoutingProfile,
        dificultad: DificultadRuta,
        puntos: List<PuntoActividad>,
        ascentMeters: Double,
        publica: Boolean = false,
        ahora: Long = System.currentTimeMillis(),
    ): RutaConvertida? {
        val limpios = RecorridoActividad.limpiar(puntos)
        if (limpios.size < 2) return null
        val trazado = RecorridoActividad.repartir(limpios, RecorridoActividad.MAX_PUNTOS)
        val waypoints = RecorridoActividad.repartir(trazado, MAX_WAYPOINTS)
            .map { WaypointDto(it.latitude, it.longitude) }
        val coordenadas = trazado.map { p ->
            val alt = p.altitude?.takeIf { it in -500.0..9000.0 }
            if (alt != null) listOf(p.longitude, p.latitude, alt) else listOf(p.longitude, p.latitude)
        }
        val geometria = GeoJsonGeometryDto(coordinates = coordenadas)
        val distancia = RecorridoActividad.distancia(trazado)
        val subida = ascentMeters.coerceAtLeast(0.0)
        val tiempo = tiempoEstimado(distancia, subida)
        val nombre = titulo.trim().ifBlank { "Ruta" }.take(MAX_TITULO)

        val peticion = RouteUploadRequest(
            clientId = clientId,
            title = nombre,
            description = null,
            difficulty = dificultad.apiValue,
            profile = tipo.apiValue,
            roundTrip = false,
            // Por defecto privada: solo la ve el usuario. Se puede cambiar después desde el ⋮ de la ruta.
            isPublic = publica,
            waypoints = waypoints,
            geometry = geometria,
            distanceMeters = distancia,
            ascentMeters = subida,
            estimatedDurationSeconds = tiempo,
        )
        val gson = Gson()
        val ruta = SavedRouteEntity(
            id = PREFIJO_LOCAL + clientId,
            title = nombre,
            distanceMeters = distancia,
            ascentMeters = subida,
            estimatedDurationSeconds = tiempo,
            difficulty = dificultad.label,
            profile = tipo.apiValue,
            // Mismo formato que las rutas descargadas (Feature con geometry), para toRouteDetail.
            geoJsonGeometry = gson.toJson(mapOf("type" to "Feature", "geometry" to geometria)),
            elevationProfileJson = gson.toJson(trazado.mapNotNull { it.altitude }),
            waypointsJson = gson.toJson(waypoints),
            createdAt = ahora,
            updatedAt = ahora,
            isPublic = publica,
            isMine = true,
        )
        return RutaConvertida(ruta, peticion)
    }
}
