package cat.ruteta.phone.data.activities

import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.follow.RouteGeo

/** Un punto GPS de una actividad, venga de Room o de la API. */
data class PuntoActividad(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val time: Long,
    val segmentIndex: Int = 0,
)

/**
 * Operaciones sobre el recorrido de una actividad: limpiar los puntos malos del GPS y aligerarlo.
 * Lo usan volver a hacer una actividad y publicarla como ruta.
 * No usa Android ni la red, así que se prueba con tests normales (RecorridoActividadTest).
 */
object RecorridoActividad {
    /** Máximo de puntos de un trazado (el mismo límite que acepta la API para una ruta). */
    const val MAX_PUNTOS = 25_000

    /** Velocidad a partir de la cual un punto se toma por un salto del GPS (≈ 180 km/h). */
    const val VELOCIDAD_MAXIMA_MS = 50.0

    /** Sin hora fiable, un salto de más de esta distancia entre dos puntos seguidos se descarta. */
    const val SALTO_MAXIMO_SIN_TIEMPO_M = 500.0

    /**
     * Quita los puntos absurdos: coordenadas fuera de rango, repetidos seguidos y saltos del GPS
     * (que exigirían ir a más de VELOCIDAD_MAXIMA_MS desde el último punto bueno).
     */
    fun limpiar(puntos: List<PuntoActividad>): List<PuntoActividad> {
        val salida = ArrayList<PuntoActividad>(puntos.size)
        for (p in puntos) {
            if (p.latitude !in -90.0..90.0 || p.longitude !in -180.0..180.0) continue
            if (p.latitude == 0.0 && p.longitude == 0.0) continue
            val anterior = salida.lastOrNull()
            if (anterior == null) {
                salida += p
                continue
            }
            val metros = RouteGeo.distance(anterior.latLng(), p.latLng())
            if (metros == 0.0) continue
            val segundos = (p.time - anterior.time) / 1000.0
            val salto = if (segundos > 0) metros / segundos > VELOCIDAD_MAXIMA_MS
            else metros > SALTO_MAXIMO_SIN_TIEMPO_M
            if (!salto) salida += p
        }
        return salida
    }

    /**
     * Elige como mucho [maximo] elementos repartidos por igual, con el primero y el último siempre
     * incluidos y en el mismo orden.
     */
    fun <T> repartir(lista: List<T>, maximo: Int): List<T> {
        require(maximo >= 2) { "Hacen falta al menos 2 elementos" }
        if (lista.size <= maximo) return lista
        val ultimo = lista.lastIndex
        return (0 until maximo).map { i -> lista[Math.round(i.toDouble() * ultimo / (maximo - 1)).toInt()] }
    }

    /** Distancia total en metros siguiendo los puntos. */
    fun distancia(puntos: List<PuntoActividad>): Double =
        puntos.zipWithNext { a, b -> RouteGeo.distance(a.latLng(), b.latLng()) }.sum()

    /** Puntos limpios y aligerados para seguir el recorrido en el mapa. */
    fun puntosParaSeguir(puntos: List<PuntoActividad>): List<LatLng> =
        repartir(limpiar(puntos), MAX_PUNTOS).map { it.latLng() }

    fun PuntoActividad.latLng() = LatLng(latitude, longitude)
}
