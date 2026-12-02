package cat.ruteta.phone.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LatLng(val latitude: Double, val longitude: Double)

class RouteViewModel : ViewModel() {

    // Lista reactiva de waypoints seleccionados para la ruta
    private val _waypoints = MutableStateFlow<List<LatLng>>(emptyList())
    val waypoints: StateFlow<List<LatLng>> = _waypoints.asStateFlow()

    // Geometría de la ruta en formato GeoJSON (String) devuelta por el backend/ORS
    private val _routeGeoJson = MutableStateFlow<String?>(null)
    val routeGeoJson: StateFlow<String?> = _routeGeoJson.asStateFlow()

    // Añadir un nuevo waypoint
    fun addWaypoint(lat: Double, lng: Double) {
        _waypoints.value = _waypoints.value + LatLng(lat, lng)
    }

    // Quitar un waypoint por su índice
    fun removeWaypoint(index: Int) {
        _waypoints.value = _waypoints.value.toMutableList().apply {
            if (index in indices) removeAt(index)
        }
    }

    // Limpiar completamente la ruta actual y waypoints
    fun clearRoute() {
        _waypoints.value = emptyList()
        _routeGeoJson.value = null
    }

    // Actualizar la geometría calculada (se conectará a la API en la Semana 3)
    fun setRouteGeoJson(geoJson: String?) {
        _routeGeoJson.value = geoJson
    }
}
