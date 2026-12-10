package cat.ruteta.phone.routes.follow

import android.content.Context
import android.os.SystemClock
import android.util.Log
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RemoteRouteRepository
import cat.ruteta.phone.data.routing.RouteNetworkClient
import cat.ruteta.phone.data.routing.RoutePreviewRequest
import cat.ruteta.phone.data.routing.RouteRepository
import cat.ruteta.phone.data.routing.RoutingProfile
import cat.ruteta.phone.data.routing.WaypointDto
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.record.RecordingManager
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.RouteSelectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Seguimiento de la ruta marcada mientras se graba una actividad.
 *
 * Funciona solo cuando hay a la vez una grabación abierta ([RecordingManager]) y una ruta
 * marcada ([RouteSelectionManager]). Con cada posición precisa del GPS actualiza un
 * [RouteProgressTracker] y publica en [state] lo que el mapa tiene que dibujar.
 *
 * Si el usuario no está en la ruta, pide a la API (`POST /api/v1/routes/preview`) el camino
 * a pie hasta el punto de entrada. Mientras no llega, o sin red, se dibuja una línea recta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object RouteFollower {
    private const val TAG = "RUTETA_FOLLOW"

    /** No se pide camino a la API si la ruta está más cerca que esto: basta la línea recta. */
    private const val MIN_APPROACH_METERS = 40.0

    /** Se vuelve a pedir el camino si la posición o el punto de entrada se mueven más que esto. */
    private const val REPLAN_METERS = 40.0

    /** Mínimo entre dos peticiones (la API admite 20 por minuto). */
    private const val MIN_REQUEST_INTERVAL_MS = 15_000L

    // Un solo hilo: el tracker y el camino de llegada no necesitan sincronización.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    private val _state = MutableStateFlow<FollowState?>(null)

    /** Estado del seguimiento, o null si no se está siguiendo ninguna ruta. */
    val state: StateFlow<FollowState?> = _state.asStateFlow()

    private var repository: RouteRepository? = null
    private var observing: Job? = null

    // Último camino de llegada recibido de la API.
    private var approachPath: List<LatLng> = emptyList()
    private var approachTarget: LatLng? = null
    private var approachOrigin: LatLng? = null
    private var lastRequestAt = 0L
    private var request: Job? = null
    private var lastPosition: LatLng? = null

    /**
     * Arranca el seguimiento (solo la primera vez). Lo llama el mapa de la grabación en curso;
     * después sigue funcionando aunque la pantalla se apague.
     */
    @Synchronized
    fun attach(context: Context, routeRepository: RouteRepository? = null) {
        if (repository == null) {
            repository = routeRepository
                ?: RemoteRouteRepository(RouteNetworkClient.create(SesionStore(context.applicationContext)))
        }
        if (observing == null) observing = scope.launch { observe() }
    }

    private suspend fun observe() {
        combine(RecordingManager.session, RouteSelectionManager.selected) { session, route ->
            if (session != null && route != null && route.points.size >= 2) FollowKey(session.activityId, route) else null
        }
            .distinctUntilChangedBy { it?.activityId to it?.route?.id }
            .collectLatest { key ->
                resetApproach()
                if (key == null) {
                    _state.value = null
                    return@collectLatest
                }
                val tracker = RouteProgressTracker(key.route.id, key.route.points)
                _state.value = tracker.state
                Log.d(TAG, "Siguiendo la ruta ${key.route.id} (${key.route.points.size} puntos)")
                GpsTrackingManager.accurateLocationFlow.collect { location ->
                    val position = LatLng(location.latitude, location.longitude)
                    lastPosition = position
                    _state.value = withApproach(tracker.update(position), position)
                }
            }
    }

    /** Cambia la línea recta hasta la ruta por el camino a pie, si lo hay y sigue sirviendo. */
    private fun withApproach(state: FollowState, position: LatLng): FollowState {
        val target = state.joinPoint ?: run {
            resetApproach()
            return state
        }
        if (state.distanceToRouteMeters < MIN_APPROACH_METERS) return state

        if (shouldRequest(position, target)) requestApproach(position, target)

        val path = approachPath
        val pathTarget = approachTarget
        return if (path.size >= 2 && pathTarget != null && RouteGeo.distance(pathTarget, target) < REPLAN_METERS) {
            state.copy(approach = listOf(position) + path)
        } else {
            state
        }
    }

    private fun shouldRequest(position: LatLng, target: LatLng): Boolean {
        if (request?.isActive == true) return false
        if (SystemClock.elapsedRealtime() - lastRequestAt < MIN_REQUEST_INTERVAL_MS) return false
        val origin = approachOrigin
        val previousTarget = approachTarget
        return origin == null || previousTarget == null ||
            RouteGeo.distance(origin, position) > REPLAN_METERS ||
            RouteGeo.distance(previousTarget, target) > REPLAN_METERS
    }

    private fun requestApproach(from: LatLng, to: LatLng) {
        val repo = repository ?: return
        lastRequestAt = SystemClock.elapsedRealtime()
        approachOrigin = from
        request = scope.launch {
            val body = RoutePreviewRequest(
                // Senderismo: admite senderos, que es por donde suelen empezar las rutas.
                profile = RoutingProfile.FOOT_HIKING.apiValue,
                waypoints = listOf(WaypointDto(from.lat, from.lng), WaypointDto(to.lat, to.lng)),
                roundTrip = false,
            )
            repo.previewRoute(body)
                .onSuccess { response ->
                    val coords = response.geometry?.coordinates.orEmpty()
                    // GeoJSON: [longitud, latitud, (altitud)]
                    approachPath = coords.filter { it.size >= 2 }.map { LatLng(it[1], it[0]) }
                    approachTarget = to
                    // Redibujar ya, sin esperar a la siguiente posición.
                    val current = _state.value
                    val position = lastPosition
                    if (current != null && position != null) _state.value = withApproach(current, position)
                }
                .onFailure { error ->
                    // Sin red o sin camino: se queda la línea recta.
                    Log.w(TAG, "No se ha podido calcular el camino hasta la ruta: ${error.message}")
                }
        }
    }

    private fun resetApproach() {
        request?.cancel()
        request = null
        approachPath = emptyList()
        approachTarget = null
        approachOrigin = null
        lastRequestAt = 0L
    }

    private data class FollowKey(val activityId: String, val route: cat.ruteta.phone.routes.RouteDetail)
}
