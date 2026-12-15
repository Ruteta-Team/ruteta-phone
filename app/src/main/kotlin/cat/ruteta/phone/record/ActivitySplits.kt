package cat.ruteta.phone.record

import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.activities.RecorridoActividad
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.follow.RouteGeo
import cat.ruteta.phone.ui.util.Fmt

/** Parciales derivados del GPS real; no une los extremos de una pausa. */
internal fun activitySplits(points: List<PuntoActividad>): List<ActivitySplit> {
    val paces = mutableListOf<Double>()
    var meters = 0.0
    var seconds = 0.0
    fun valid(p: PuntoActividad) =
        p.latitude in -90.0..90.0 && p.longitude in -180.0..180.0
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        if (a.segmentIndex != b.segmentIndex || !valid(a) || !valid(b)) continue
        var duration = (b.time.toDouble() - a.time.toDouble()) / 1000.0
        if (duration <= 0) continue
        var distance = RouteGeo.distance(LatLng(a.latitude, a.longitude), LatLng(b.latitude, b.longitude))
        if (!distance.isFinite() || distance / duration > RecorridoActividad.VELOCIDAD_MAXIMA_MS) continue
        // Las paradas dentro del mismo segmento siguen siendo tiempo activo.
        if (distance == 0.0) {
            seconds += duration
            continue
        }
        while (meters + distance >= 1000.0) {
            val needed = 1000.0 - meters
            val elapsed = duration * (needed / distance)
            paces += seconds + elapsed
            distance -= needed
            duration -= elapsed
            meters = 0.0
            seconds = 0.0
        }
        meters += distance
        seconds += duration
    }
    if (meters >= 1.0 && seconds > 0) paces += seconds / (meters / 1000.0)
    val fastest = paces.minOrNull() ?: return emptyList()
    return paces.mapIndexed { index, pace ->
        ActivitySplit(index + 1, Fmt.pace(pace), (fastest / pace).toFloat().coerceIn(0f, 1f))
    }
}
