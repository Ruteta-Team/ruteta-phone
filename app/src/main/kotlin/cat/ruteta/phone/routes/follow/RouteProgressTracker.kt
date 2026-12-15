package cat.ruteta.phone.routes.follow

import cat.ruteta.phone.routes.LatLng

/** En qué punto del seguimiento está el usuario. */
enum class FollowPhase {
    /** Todavía no ha entrado en la ruta: hay que llevarle hasta ella. */
    APPROACHING,

    /** Va por la ruta. */
    ON_ROUTE,

    /** Había entrado en la ruta y se ha salido. */
    OFF_ROUTE,

    /** Ha llegado al final de la ruta. */
    FINISHED,
}

/** Lo que el mapa necesita para dibujar el seguimiento. */
data class FollowState(
    val routeId: String,
    val phase: FollowPhase,
    /** Tramo de la ruta que falta por recorrer (la línea lila). Lo recorrido ya no está. */
    val remaining: List<LatLng>,
    /** Camino hasta la ruta (vacío si ya va por ella). */
    val approach: List<LatLng>,
    /** Punto de la ruta por el que entrar (null si ya va por ella). */
    val joinPoint: LatLng?,
    /** Distancia en metros desde la posición hasta la ruta. */
    val distanceToRouteMeters: Double,
    /** Metros de ruta que faltan. */
    val remainingMeters: Double,
)

/**
 * Sigue el avance de una posición sobre una ruta. No sabe nada de Android ni de la red:
 * recibe posiciones y devuelve qué dibujar, así que se prueba con tests normales.
 *
 * Reglas:
 *  - Se entra en la ruta al pasar a menos de [joinMeters] de ella, por el punto más cercano
 *    (no hace falta empezar en el inicio). Lo anterior a ese punto se da por recorrido.
 *  - El avance solo va hacia delante: un salto del GPS hacia atrás no devuelve la línea.
 *  - Se considera que el usuario se ha salido a más de [leaveMeters]; para volver tiene que
 *    acercarse a menos de [joinMeters] (la diferencia evita parpadeos en el límite).
 *  - La ruta se da por terminada cuando faltan [finishMeters] o menos.
 */
class RouteProgressTracker(
    val routeId: String,
    private val points: List<LatLng>,
    private val joinMeters: Double = JOIN_METERS,
    private val leaveMeters: Double = LEAVE_METERS,
    private val finishMeters: Double = FINISH_METERS,
) {
    private val cumulative = RouteGeo.cumulative(points)
    private val totalMeters = cumulative.lastOrNull() ?: 0.0

    /** Punto de la ruta hasta el que ha llegado el usuario; null si todavía no ha entrado. */
    private var progress: RouteGeo.Projection? = null
    private var phase = FollowPhase.APPROACHING

    var state: FollowState = FollowState(
        routeId = routeId,
        phase = FollowPhase.APPROACHING,
        remaining = points,
        approach = emptyList(),
        joinPoint = null,
        distanceToRouteMeters = 0.0,
        remainingMeters = totalMeters,
    )
        private set

    /** Actualiza el seguimiento con una posición nueva y devuelve el estado resultante. */
    fun update(position: LatLng): FollowState {
        if (points.size < 2 || phase == FollowPhase.FINISHED) return state

        val current = progress
        state = if (current == null) {
            beforeJoining(position)
        } else {
            afterJoining(position, current)
        }
        return state
    }

    private fun beforeJoining(position: LatLng): FollowState {
        val entry = RouteGeo.firstWithin(points, cumulative, position, joinMeters)
        if (entry != null) {
            progress = entry
            return onRoute(entry)
        }
        val target = RouteGeo.nearest(points, cumulative, position)!!
        phase = FollowPhase.APPROACHING
        return awayFromRoute(position, target, remaining = points, remainingMeters = totalMeters)
    }

    private fun afterJoining(position: LatLng, current: RouteGeo.Projection): FollowState {
        // Si ya estaba fuera, para volver tiene que acercarse más que para salirse.
        val threshold = if (phase == FollowPhase.OFF_ROUTE) joinMeters else leaveMeters
        val match = RouteGeo.firstWithin(points, cumulative, position, threshold, current.segment)
        if (match != null) {
            val advanced = if (match.alongMeters > current.alongMeters) match else current
            progress = advanced
            return onRoute(advanced, distance = match.distanceMeters)
        }
        // Fuera de la ruta: le llevamos al punto más cercano de lo que le queda.
        val target = RouteGeo.nearest(points, cumulative, position, current.segment)!!
        phase = FollowPhase.OFF_ROUTE
        return awayFromRoute(
            position,
            target,
            remaining = RouteGeo.remainingFrom(points, current.segment, current.point),
            remainingMeters = totalMeters - current.alongMeters,
        )
    }

    private fun onRoute(at: RouteGeo.Projection, distance: Double = at.distanceMeters): FollowState {
        val left = (totalMeters - at.alongMeters).coerceAtLeast(0.0)
        phase = if (left <= finishMeters) FollowPhase.FINISHED else FollowPhase.ON_ROUTE
        return FollowState(
            routeId = routeId,
            phase = phase,
            remaining = if (phase == FollowPhase.FINISHED) emptyList() else RouteGeo.remainingFrom(points, at.segment, at.point),
            approach = emptyList(),
            joinPoint = null,
            distanceToRouteMeters = distance,
            remainingMeters = left,
        )
    }

    private fun awayFromRoute(
        position: LatLng,
        target: RouteGeo.Projection,
        remaining: List<LatLng>,
        remainingMeters: Double,
    ) = FollowState(
        routeId = routeId,
        phase = phase,
        remaining = remaining,
        // Línea recta provisional; RouteFollower la cambia por el camino a pie de la API.
        approach = listOf(position, target.point),
        joinPoint = target.point,
        distanceToRouteMeters = target.distanceMeters,
        remainingMeters = remainingMeters,
    )

    companion object {
        const val JOIN_METERS = 30.0
        const val LEAVE_METERS = 50.0
        const val FINISH_METERS = 20.0
    }
}
