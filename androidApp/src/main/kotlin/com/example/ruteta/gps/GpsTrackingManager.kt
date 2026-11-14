package com.example.ruteta.gps

import android.location.Location
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TrackingStatus {
    object Idle : TrackingStatus
    object Tracking : TrackingStatus
    object Paused : TrackingStatus
    data class Error(val message: String) : TrackingStatus
}

object GpsTrackingManager {
    private val _status = MutableStateFlow<TrackingStatus>(TrackingStatus.Idle)
    val status = _status.asStateFlow()

    private val _locationFlow = MutableSharedFlow<Location>(extraBufferCapacity = 64)
    val locationFlow = _locationFlow.asSharedFlow()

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
