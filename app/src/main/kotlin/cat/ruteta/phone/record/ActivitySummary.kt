package cat.ruteta.phone.record

import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.ui.screens.FeedPostItem
import cat.ruteta.phone.ui.util.Fmt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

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
    /** Trazado real (si lo hay). Vacío -> se dibuja el mapa de muestra del Feed. */
    val points: List<LatLng> = emptyList(),
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val heartRateSamples: List<Int> = emptyList(),
)

fun estimateCalories(km: Double, type: ActivityType): String =
    "≈ ${(km * if (type == ActivityType.RUNNING) 65 else 50).roundToInt()} kcal"

fun generateHeartRateSamples(
    count: Int = 30,
    avgBpm: Int = 148,
    maxBpm: Int = 174,
): List<Int> {
    val minBpm = (avgBpm - (maxBpm - avgBpm) * 0.8).roundToInt().coerceAtLeast(85)
    val totalCount = count.coerceIn(10, 100)
    return (0 until totalCount).map { i ->
        val progress = i.toDouble() / (totalCount - 1).coerceAtLeast(1)
        val base = minBpm + (maxBpm - minBpm) * (1.0 - Math.exp(-2.5 * progress))
        val variation = 5.0 * sin(i * 0.7) + 3.0 * cos(i * 1.3)
        val peak = if (progress in 0.60..0.85) 7.0 * sin((progress - 0.60) / 0.25 * Math.PI) else 0.0
        (base + variation + peak).roundToInt().coerceIn(minBpm, maxBpm)
    }
}

/**
 * Calcula el número de parciales para una distancia dada en km.
 * Si la distancia es menor de 1 km (ej: 0,6 km), cuenta como 1 parcial de 600m.
 * Si tiene un resto final (ej: 2,6 km), el tramo final (< 1 km) cuenta como parcial a parte.
 */
fun calculateSplitCount(km: Double): Int {
    if (km <= 0.0) return 0
    val fullKm = floor(km).toInt()
    val remKm = km - fullKm
    val count = fullKm + (if (remKm > 0.001) 1 else 0)
    return count.coerceIn(1, 20)
}

/**
 * Resumen a partir de una publicación del Feed.
 * Desnivel, calorías y parciales son de EJEMPLO: FeedPostItem aún no los guarda.
 */
fun FeedPostItem.toSummary(): ActivitySummary {
    val km = Fmt.parseKm(distance)
    val basePace = Fmt.parsePaceSeconds(pace).coerceAtLeast(1)
    val count = calculateSplitCount(km)
    val secs = if (count > 0) {
        (0 until count).map { i -> basePace * (1 + 0.05 * sin(i * 1.3)) }
    } else emptyList()
    val fastest = secs.minOrNull() ?: 1.0
    val avgHr = if (activityType == ActivityType.RUNNING) 148 else 118
    val maxHr = if (activityType == ActivityType.RUNNING) 174 else 138
    val hrSamples = generateHeartRateSamples(count = 30, avgBpm = avgHr, maxBpm = maxHr)
    return ActivitySummary(
        id = id,
        title = title,
        type = activityType,
        authorName = authorName,
        whenLabel = timeAgo,
        distance = distance,
        duration = duration,
        pace = pace,
        elevation = "+${(km * 18).roundToInt()} m",
        calories = estimateCalories(km, activityType),
        splits = secs.mapIndexed { i, s ->
            ActivitySplit(km = i + 1, pace = Fmt.pace(s), fraction = (fastest / s).toFloat())
        },
        averageHeartRate = avgHr,
        maxHeartRate = maxHr,
        heartRateSamples = hrSamples,
    )
}

/**
 * Resumen a partir de una actividad de la API (en el Perfil).
 */
fun RemoteActivitySummary.toSummary(authorName: String): ActivitySummary {
    val km = distanceMeters / 1000.0
    val paceSecs = if (distanceMeters < 20.0) 0.0 else activeDurationSeconds / km
    val type = ActivityType.fromStored(activityType) ?: ActivityType.RUNNING
    val basePace = paceSecs.coerceAtLeast(1.0)

    val count = calculateSplitCount(km)
    val secs = if (count > 0) {
        (0 until count).map { i -> basePace * (1 + 0.05 * sin(i * 1.3)) }
    } else emptyList()
    val fastest = secs.minOrNull() ?: 1.0
    val splits = secs.mapIndexed { i, s ->
        ActivitySplit(km = i + 1, pace = Fmt.pace(s), fraction = (fastest / s).toFloat())
    }

    // El gráfico de pulso solo se muestra si la actividad tiene datos de pulso registrados
    val hasHeartRate = averageHeartRate != null || heartRateSampleCount > 0
    val avgHr = averageHeartRate?.roundToInt() ?: if (type == ActivityType.RUNNING) 148 else 118
    val maxHr = maxHeartRate?.roundToInt() ?: (avgHr + 26)
    val sampleCount = if (heartRateSampleCount > 0) heartRateSampleCount.coerceIn(15, 60) else 30
    val hrSamples = if (hasHeartRate) {
        generateHeartRateSamples(count = sampleCount, avgBpm = avgHr, maxBpm = maxHr)
    } else emptyList()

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
        splits = splits,
        points = emptyList(),
        averageHeartRate = if (hasHeartRate) avgHr else null,
        maxHeartRate = if (hasHeartRate) maxHr else null,
        heartRateSamples = hrSamples,
    )
}
