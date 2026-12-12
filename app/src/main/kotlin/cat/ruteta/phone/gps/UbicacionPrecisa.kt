package cat.ruteta.phone.gps

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Una posición más antigua que esto no sirve para marcar un waypoint. */
private const val MAX_EDAD_MS = 15_000L

/** Lo que se espera, como mucho, a que el GPS dé una posición nueva. */
private const val ESPERA_MS = 10_000L

/**
 * Posición actual con 25 m de error o menos, el mismo límite que los puntos del recorrido, o null
 * si no se consigue en 10 segundos.
 *
 * Si la última posición del GPS es buena y reciente, se usa esa. Si no, se pide una nueva: parado,
 * el GPS no envía posiciones (solo avisa cada metro), así que una antigua no siempre es un fallo.
 */
@SuppressLint("MissingPermission")
suspend fun ubicacionPrecisa(context: Context): Location? {
    GpsTrackingManager.lastLocation.value?.let { if (esBuena(it)) return it }
    if (!LocationTrackingService.hasLocationPermission(context)) return null
    return try {
        withTimeoutOrNull(ESPERA_MS) {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .await()
        }?.takeIf(GpsTrackingManager::isAccurate)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** Precisa (≤ 25 m) y de hace como mucho 15 segundos. */
private fun esBuena(location: Location): Boolean {
    val edadMs = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000
    return GpsTrackingManager.isAccurate(location) && edadMs <= MAX_EDAD_MS
}
