package cat.ruteta.phone.record

import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.ui.util.Fmt
import kotlin.math.roundToInt

data class ActivitySplit(
    val km: Int,
    val pace: String,
    /** 0..1, relativo al parcial más rápido (barra más larga = más rápido). */
    val fraction: Float,
)

data class ActivitySummary(
    val id: String,
    val title: String,
    val type: ActivityType,
    val authorName: String,
    val whenLabel: String,
    val distance: String,
    val duration: String,
    val pace: String,
    val elevation: String,
    val calories: String,
    val splits: List<ActivitySplit>,
    /** Trazado real (si lo hay). Vacío -> se muestra «Sense traçat GPS». */
    val points: List<LatLng> = emptyList(),
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val heartRateSamples: List<Int> = emptyList(),
)

fun estimateCalories(km: Double, type: ActivityType): String =
    "≈ ${(km * if (type == ActivityType.RUNNING) 65 else 50).roundToInt()} kcal"

fun RemoteActivitySummary.toSummary(
    authorName: String,
    samples: List<Double> = emptyList(),
): ActivitySummary {
    val pulse = samples.filter { it.isFinite() && it > 0.0 }
    val km = distanceMeters / 1000.0
    val type = ActivityType.fromStored(activityType) ?: ActivityType.RUNNING

    return ActivitySummary(
        id = id,
        title = title,
        type = type,
        authorName = authorName,
        whenLabel = Fmt.activityDate(startedAt),
        distance = Fmt.distanceKm(distanceMeters.toDouble()),
        duration = Fmt.duration(activeDurationSeconds),
        pace = Fmt.paceFor(distanceMeters.toDouble(), activeDurationSeconds),
        elevation = Fmt.elevation(ascentMeters.toDouble()),
        calories = estimateCalories(km, type),
        splits = emptyList(),
        points = emptyList(),
        averageHeartRate = averageHeartRate?.roundToInt() ?: pulse.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
        maxHeartRate = maxHeartRate?.roundToInt() ?: pulse.maxOrNull()?.roundToInt(),
        heartRateSamples = pulse.map { it.roundToInt() },
    )
}
