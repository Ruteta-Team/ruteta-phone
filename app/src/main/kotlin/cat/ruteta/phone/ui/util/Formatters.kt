package cat.ruteta.phone.ui.util

import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** Formato de números tal y como los muestra el Feed: "10,4 km", "5:14 /km", "54:31". */
object Fmt {
    private val es: Locale = Locale.forLanguageTag("es-ES")
    private val ca = Locale.forLanguageTag("ca")
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", ca)
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", ca)

    /** Formats epoch milliseconds relative to today in the clock's time zone. */
    fun activityDate(timestampMillis: Long, clock: Clock = Clock.systemDefaultZone()): String {
        val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(clock.zone)
        val today = Instant.now(clock).atZone(clock.zone).toLocalDate()
        val dayLabel = when (ChronoUnit.DAYS.between(dateTime.toLocalDate(), today)) {
            0L -> "Avui"
            1L -> "Ahir"
            2L -> "Abans-d’ahir"
            else -> dateTime.format(dateFormat)
        }
        return "$dayLabel, ${dateTime.format(timeFormat)}"
    }

    /** Shared GPS wording; accuracy is classified by GpsTrackingManager at the call site. */
    fun gpsStatusLabel(
        status: cat.ruteta.phone.gps.TrackingStatus,
        tracking: Boolean,
        accuracy: Float?,
        accurate: Boolean,
    ): String = when {
        status is cat.ruteta.phone.gps.TrackingStatus.Error -> "GPS no disponible"
        !tracking -> "GPS inactiu"
        accuracy == null || !accuracy.isFinite() || accuracy < 0f -> "Cercant senyal GPS"
        accurate -> "GPS precís · ±${accuracy.roundToInt()} m"
        else -> "GPS imprecís · ±${accuracy.roundToInt()} m"
    }

    fun distanceKm(meters: Double): String = String.format(es, "%.1f km", meters / 1000.0)

    fun duration(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format(es, "%d:%02d:%02d", h, m, s) else String.format(es, "%02d:%02d", m, s)
    }

    fun pace(secondsPerKm: Double): String {
        if (secondsPerKm.isNaN() || secondsPerKm.isInfinite() || secondsPerKm <= 0 || secondsPerKm > 3599) {
            return "--:-- /km"
        }
        val total = secondsPerKm.toInt()
        return String.format(es, "%d:%02d /km", total / 60, total % 60)
    }

    /** Ritmo medio; hasta que no hay un mínimo de distancia no tiene sentido calcularlo. */
    fun paceFor(distanceMeters: Double, elapsedSeconds: Long): String =
        if (distanceMeters < 20.0) pace(Double.NaN) else pace(elapsedSeconds / (distanceMeters / 1000.0))

    fun averageSpeedFor(distanceMeters: Double, elapsedSeconds: Long): String {
        if (!distanceMeters.isFinite() || distanceMeters < 20.0 || elapsedSeconds <= 0) {
            return "— km/h"
        }
        return String.format(es, "%.1f km/h", distanceMeters / elapsedSeconds * 3.6)
    }

    fun elevation(meters: Double): String = String.format(es, "+%d m", meters.roundToInt())

    /** "10,4 km" -> 10.4 */
    fun parseKm(text: String): Double =
        text.substringBefore(' ').replace(',', '.').toDoubleOrNull() ?: 0.0

    /** "5:14 /km" -> 314 (segundos por km) */
    fun parsePaceSeconds(text: String): Int {
        val parts = text.substringBefore(' ').split(':')
        val m = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val s = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return m * 60 + s
    }
}
