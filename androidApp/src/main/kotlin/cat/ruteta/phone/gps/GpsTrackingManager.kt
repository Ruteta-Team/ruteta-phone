package cat.ruteta.phone.gps

import android.location.Location
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter

sealed interface TrackingStatus {
    object Idle : TrackingStatus
    object Tracking : TrackingStatus
    object Paused : TrackingStatus
    data class Error(val message: String) : TrackingStatus
}

object GpsTrackingManager {
    private val _status = MutableStateFlow<TrackingStatus>(TrackingStatus.Idle)
    val status = _status.asStateFlow()

    /** Error máximo (en metros) para considerar buena una posición al grabar. */
    const val MAX_ACCURACY_METERS = 25f

    private val _locationFlow = MutableSharedFlow<Location>(extraBufferCapacity = 64)
    /** Todas las posiciones, también las imprecisas. Para enseñar la ubicación en el mapa. */
    val locationFlow = _locationFlow.asSharedFlow()

    /**
     * Solo las posiciones con precisión conocida y de MAX_ACCURACY_METERS o menos.
     * Para grabar actividades: evita saltos y zigzags en el trazado.
     */
    val accurateLocationFlow: Flow<Location> = locationFlow.filter { isAccurate(it) }

    fun isAccurate(location: Location): Boolean =
        location.hasAccuracy() && location.accuracy <= MAX_ACCURACY_METERS

    private val _lastLocation = MutableStateFlow<Location?>(null)
    val lastLocation = _lastLocation.asStateFlow()

    fun updateStatus(newStatus: TrackingStatus) {
        _status.value = newStatus
    }

    suspend fun emitLocation(location: Location) {
        _lastLocation.value = location
        _locationFlow.emit(location)
    }
}
