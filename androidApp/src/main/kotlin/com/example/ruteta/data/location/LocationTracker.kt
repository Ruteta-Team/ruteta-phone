package com.example.ruteta.data.location

import com.example.ruteta.model.GpsPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

/**
 * Interfaz para el proveedor de ubicación y seguimiento GPS.
 * Desacopla la UI y los ViewModels de las fuentes directas de hardware o simulación.
 */
interface LocationTracker {
    val locationFlow: Flow<GpsPoint?>
    fun startTracking(isSimulation: Boolean = true)
    fun stopTracking()
    fun reset()
}

/**
 * Implementación optimizada de seguimiento GPS con cálculo geodésico Haversine.
 * Ejecuta el cálculo y generación en Dispatchers.Default sin bloquear el hilo principal.
 */
class DefaultLocationTracker(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
) : LocationTracker {

    private val _locationFlow = MutableStateFlow<GpsPoint?>(null)
    override val locationFlow: Flow<GpsPoint?> = _locationFlow.asStateFlow()

    private var trackingJob: Job? = null
    private var simulationStep = 0

    // Coordenadas base en Mallorca (Serra de Tramuntana - Gorg Blau / Puig Major)
    private var currentLat = 39.7820
    private var currentLng = 2.7950
    private var currentAlt = 540.0

    override fun startTracking(isSimulation: Boolean) {
        if (trackingJob?.isActive == true) return

        trackingJob = scope.launch {
            if (_locationFlow.value == null) {
                _locationFlow.value = GpsPoint(currentLat, currentLng, currentAlt)
            }

            while (isActive) {
                delay(1000L)
                if (isSimulation) {
                    simulationStep++
                    // Simulación geodésica con variaciones naturales de altitud y trazado
                    currentLat += 0.00012 * cos(simulationStep * 0.12)
                    currentLng += 0.00015 * sin(simulationStep * 0.10)
                    currentAlt += sin(simulationStep * 0.08) * 1.6
                    _locationFlow.value = GpsPoint(
                        latitude = currentLat,
                        longitude = currentLng,
                        altitude = currentAlt.coerceAtLeast(80.0),
                        timestamp = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    override fun stopTracking() {
        trackingJob?.cancel()
        trackingJob = null
    }

    override fun reset() {
        stopTracking()
        simulationStep = 0
        currentLat = 39.7820
        currentLng = 2.7950
        currentAlt = 540.0
        _locationFlow.value = null
    }

    companion object {
        private const val EARTH_RADIUS_KM = 6371.0

        /**
         * Fórmula Haversine para calcular la distancia en kilómetros entre dos coordenadas GPS.
         */
        fun calculateDistanceKm(p1: GpsPoint, p2: GpsPoint): Double {
            val dLat = Math.toRadians(p2.latitude - p1.latitude)
            val dLon = Math.toRadians(p2.longitude - p1.longitude)
            val lat1 = Math.toRadians(p1.latitude)
            val lat2 = Math.toRadians(p2.latitude)

            val a = sin(dLat / 2).pow(2) + sin(dLon / 2).pow(2) * cos(lat1) * cos(lat2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_KM * c
        }
    }
}
