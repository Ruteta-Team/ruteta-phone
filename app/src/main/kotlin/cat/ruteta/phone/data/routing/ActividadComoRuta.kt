package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.activities.RecorridoActividad

/**
 * Convierte el recorrido de una actividad en la petición de POST /api/v1/routes, para publicarla
 * como ruta y poder hacerla después con «Començar».
 *
 * No usa Android ni la red, así que se prueba con tests normales (ActividadComoRutaTest).
 * Límites del contrato (metodos_api.md de ruteta-back, apartado 11):
 *  - geometry: de 2 a 25 000 puntos [lon, lat] o [lon, lat, alt], con altitud de -500 a 9000 m;
 *  - waypoints: de 2 a 50;
 *  - profile: solo "foot-walking" o "foot-hiking" (no hay perfil de correr);
 *  - title: 100 caracteres como máximo.
 */
object ActividadComoRuta {
    const val MAX_WAYPOINTS = 50
    const val MAX_TITULO = 100

    /**
     * Monta la petición. Devuelve null si, después de limpiar, no quedan al menos dos puntos
     * distintos (no hay recorrido que publicar).
     *
     * @param activityId UUID de la actividad. Se usa como clientId: si se reintenta, el servidor
     *   devuelve la misma ruta en lugar de crear otra.
     * @param ascentMeters desnivel positivo de la actividad, tal como lo calculó el servidor.
     * @param activeDurationSeconds tiempo en movimiento, que se guarda como tiempo estimado.
     * @param publica si otros usuarios pueden verla (isPublic).
     */
    fun peticion(
        activityId: String,
        titulo: String,
        puntos: List<PuntoActividad>,
        ascentMeters: Double,
        activeDurationSeconds: Long,
        publica: Boolean = false,
    ): RouteUploadRequest? {
        val limpios = RecorridoActividad.limpiar(puntos)
        if (limpios.size < 2) return null
        val trazado = RecorridoActividad.repartir(limpios, RecorridoActividad.MAX_PUNTOS)
        val waypoints = RecorridoActividad.repartir(trazado, MAX_WAYPOINTS)
            .map { WaypointDto(it.latitude, it.longitude) }
        val coordenadas = trazado.map { p ->
            val alt = p.altitude?.takeIf { it in -500.0..9000.0 }
            if (alt != null) listOf(p.longitude, p.latitude, alt) else listOf(p.longitude, p.latitude)
        }
        return RouteUploadRequest(
            clientId = activityId,
            title = titulo.trim().ifBlank { "Ruta" }.take(MAX_TITULO),
            description = null,
            difficulty = "MODERADA",
            profile = RoutingProfile.FOOT_WALKING.apiValue,
            roundTrip = false,
            isPublic = publica,
            waypoints = waypoints,
            geometry = GeoJsonGeometryDto(coordinates = coordenadas),
            distanceMeters = RecorridoActividad.distancia(trazado),
            ascentMeters = ascentMeters.coerceAtLeast(0.0),
            estimatedDurationSeconds = activeDurationSeconds.coerceAtLeast(0),
        )
    }
}
