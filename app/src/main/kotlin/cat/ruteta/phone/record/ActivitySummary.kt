package cat.ruteta.phone.record

import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.ui.components.ActivityType
import cat.ruteta.phone.ui.screens.FeedPostItem
import cat.ruteta.phone.ui.util.Fmt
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
)

fun estimateCalories(km: Double, type: ActivityType): String =
    "≈ ${(km * if (type == ActivityType.CARRERA) 65 else 50).roundToInt()} kcal"
    "≈ ${(km * if (type == ActivityType.CAMINAR) 65 else 50).roundToInt()} kcal"

/**
 * Resumen a partir de una publicación del Feed.
 * Desnivel, calorías y parciales son de EJEMPLO: FeedPostItem aún no los guarda.
 */
fun FeedPostItem.toSummary(): ActivitySummary {
    val km = Fmt.parseKm(distance)
    val basePace = Fmt.parsePaceSeconds(pace).coerceAtLeast(1)
    val count = floor(km).toInt().coerceIn(1, 20)
    val secs = (0 until count).map { i -> basePace * (1 + 0.05 * sin(i * 1.3)) }
    val fastest = secs.min()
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
    )
}
