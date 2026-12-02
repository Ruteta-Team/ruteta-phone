package cat.ruteta.phone.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.ruteta.phone.data.routing.RemoteRouteRepository
import cat.ruteta.phone.data.routing.RouteMetrics
import cat.ruteta.phone.data.routing.RouteNetworkClient
import cat.ruteta.phone.data.routing.RoutePreviewRequest
import cat.ruteta.phone.data.routing.RouteRepository
import cat.ruteta.phone.data.routing.RoutingProfile
import cat.ruteta.phone.data.routing.WaypointDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LatLng(val latitude: Double, val longitude: Double)

class RouteViewModel(
    private val repository: RouteRepository,
) : ViewModel() {

    constructor() : this(RemoteRouteRepository())

    // Lista reactiva de waypoints seleccionados para la ruta
    private val _waypoints = MutableStateFlow<List<LatLng>>(emptyList())
    val waypoints: StateFlow<List<LatLng>> = _waypoints.asStateFlow()

    // Geometría de la ruta en formato GeoJSON (String) devuelta por el backend/ORS
    private val _routeGeoJson = MutableStateFlow<String?>(null)
    val routeGeoJson: StateFlow<String?> = _routeGeoJson.asStateFlow()

    // Perfil peatonal activo ("foot-walking" o "foot-hiking")
    private val _profile = MutableStateFlow(RoutingProfile.FOOT_WALKING)
    val profile: StateFlow<RoutingProfile> = _profile.asStateFlow()

    // Opción de ruta de ida y vuelta
    private val _roundTrip = MutableStateFlow(false)
    val roundTrip: StateFlow<Boolean> = _roundTrip.asStateFlow()

    // Métricas normalizadas devueltas por POST /api/routes/preview
    private val _metrics = MutableStateFlow<RouteMetrics?>(null)
    val metrics: StateFlow<RouteMetrics?> = _metrics.asStateFlow()

    // Estado de carga y error recuperable
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var previewJob: Job? = null

    // Añadir un nuevo waypoint
    fun addWaypoint(lat: Double, lng: Double) {
        _waypoints.update { it + LatLng(lat, lng) }
        _errorMessage.value = null
        schedulePreviewCalculation()
    }

    // Actualizar coordenadas de un waypoint existente (edición/arrastre)
    fun updateWaypoint(index: Int, lat: Double, lng: Double) {
        _waypoints.update { current ->
            if (index !in current.indices) return@update current
            current.toMutableList().apply { this[index] = LatLng(lat, lng) }
        }
        _errorMessage.value = null
        schedulePreviewCalculation()
    }

    // Quitar un waypoint por su índice
    fun removeWaypoint(index: Int) {
        _waypoints.update { current ->
            if (index !in current.indices) return@update current
            current.toMutableList().apply { removeAt(index) }
        }
        _errorMessage.value = null
        schedulePreviewCalculation()
    }

    // Quitar el último waypoint añadido
    fun removeLastWaypoint() {
        val currentSize = _waypoints.value.size
        if (currentSize > 0) {
            removeWaypoint(currentSize - 1)
        }
    }

    // Cambiar perfil peatonal (foot-walking / foot-hiking)
    fun setProfile(newProfile: RoutingProfile) {
        if (_profile.value == newProfile) return
        _profile.value = newProfile
        _errorMessage.value = null
        if (_waypoints.value.size >= 2) {
            schedulePreviewCalculation(debounceMs = 0L)
        }
    }

    // Activar o desactivar ida y vuelta (roundTrip)
    fun setRoundTrip(enabled: Boolean) {
        if (_roundTrip.value == enabled) return
        _roundTrip.value = enabled
        _errorMessage.value = null
        if (_waypoints.value.size >= 2) {
            schedulePreviewCalculation(debounceMs = 0L)
        }
    }

    fun toggleRoundTrip() {
        setRoundTrip(!_roundTrip.value)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // Limpiar completamente la ruta actual y waypoints
    fun clearRoute() {
        previewJob?.cancel()
        _waypoints.value = emptyList()
        _routeGeoJson.value = null
        _metrics.value = null
        _isLoading.value = false
        _errorMessage.value = null
    }

    // Actualizar la geometría manualmente si es necesario
    fun setRouteGeoJson(geoJson: String?) {
        _routeGeoJson.value = geoJson
    }

    // Reintentar cálculo de la ruta actual (recuperación tras error)
    fun requestRoutePreview() {
        schedulePreviewCalculation(debounceMs = 0L)
    }

    private fun schedulePreviewCalculation(debounceMs: Long = 250L) {
        previewJob?.cancel()
        val currentWaypoints = _waypoints.value
        if (currentWaypoints.size < 2) {
            _routeGeoJson.value = null
            _metrics.value = null
            _isLoading.value = false
            return
        }

        previewJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            _isLoading.value = true
            _errorMessage.value = null

            val request = RoutePreviewRequest(
                profile = _profile.value.apiValue,
                waypoints = currentWaypoints.map { WaypointDto(it.latitude, it.longitude) },
                roundTrip = _roundTrip.value,
            )

            repository.previewRoute(request)
                .onSuccess { response ->
                    _routeGeoJson.value = RouteNetworkClient.gson.toJson(response)
                    _metrics.value = RouteMetrics(
                        distanceMeters = response.distanceMeters,
                        ascentMeters = response.ascentMeters,
                        estimatedDurationSeconds = response.estimatedDurationSeconds,
                        provider = response.provider,
                    )
                    _isLoading.value = false
                }
                .onFailure { error ->
                    // Error recuperable: no borra waypoints ni guarda ruta incompleta
                    _routeGeoJson.value = null
                    _metrics.value = null
                    _isLoading.value = false
                    _errorMessage.value = error.message ?: "No se pudo calcular la ruta."
                }
        }
    }
}
