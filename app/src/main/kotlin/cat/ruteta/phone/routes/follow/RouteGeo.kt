package cat.ruteta.phone.routes.follow

import cat.ruteta.phone.routes.LatLng
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cálculos geométricos sobre una ruta (lista de puntos en orden de paso).
 *
 * Para proyectar un punto sobre un tramo se usa una aproximación plana alrededor del punto
 * (equirectangular): en tramos de pocos cientos de metros el error es de centímetros.
 */
internal object RouteGeo {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Distancia en metros entre dos puntos (haversine). */
    fun distance(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(1 - h))
    }

    /** Metros acumulados desde el inicio de la ruta hasta cada punto. cumulative[0] = 0. */
    fun cumulative(points: List<LatLng>): DoubleArray {
        val out = DoubleArray(points.size)
        for (i in 1 until points.size) out[i] = out[i - 1] + distance(points[i - 1], points[i])
        return out
    }

    /** Resultado de proyectar una posición sobre el tramo [segment] → [segment + 1]. */
    data class Projection(
        /** Índice del primer punto del tramo. */
        val segment: Int,
        /** Posición dentro del tramo: 0 = inicio, 1 = final. */
        val fraction: Double,
        /** Punto de la ruta más cercano a la posición. */
        val point: LatLng,
        /** Distancia en metros de la posición a la ruta. */
        val distanceMeters: Double,
        /** Metros recorridos desde el inicio de la ruta hasta [point]. */
        val alongMeters: Double,
    )

    /** Proyecta [p] sobre el tramo que empieza en el punto [segment]. */
    fun project(points: List<LatLng>, cumulative: DoubleArray, segment: Int, p: LatLng): Projection {
        val a = points[segment]
        val b = points[segment + 1]
        // Coordenadas planas en metros con origen en a.
        val kx = 111_320.0 * cos(Math.toRadians(p.lat))
        val ky = 110_574.0
        val bx = (b.lng - a.lng) * kx
        val by = (b.lat - a.lat) * ky
        val px = (p.lng - a.lng) * kx
        val py = (p.lat - a.lat) * ky
        val len2 = bx * bx + by * by
        val t = if (len2 == 0.0) 0.0 else ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
        val point = LatLng(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)
        val segLength = cumulative[segment + 1] - cumulative[segment]
        return Projection(
            segment = segment,
            fraction = t,
            point = point,
            distanceMeters = distance(p, point),
            alongMeters = cumulative[segment] + segLength * t,
        )
    }

    /** Proyección más cercana a [p] entre los tramos [fromSegment] y el final. */
    fun nearest(points: List<LatLng>, cumulative: DoubleArray, p: LatLng, fromSegment: Int = 0): Projection? {
        var best: Projection? = null
        for (s in fromSegment.coerceAtLeast(0) until points.size - 1) {
            val proj = project(points, cumulative, s, p)
            if (best == null || proj.distanceMeters < best.distanceMeters) best = proj
        }
        return best
    }

    /**
     * Primera zona de la ruta (desde [fromSegment], en orden de paso) que pasa a menos de
     * [thresholdMeters] de [p]; dentro de esa zona, el punto más cercano.
     *
     * Se usa en lugar del más cercano a secas porque en las rutas circulares el inicio y el
     * final coinciden: el más cercano podría ser el final y la ruta se daría por terminada.
     */
    fun firstWithin(
        points: List<LatLng>,
        cumulative: DoubleArray,
        p: LatLng,
        thresholdMeters: Double,
        fromSegment: Int = 0,
    ): Projection? {
        var best: Projection? = null
        for (s in fromSegment.coerceAtLeast(0) until points.size - 1) {
            val proj = project(points, cumulative, s, p)
            if (proj.distanceMeters <= thresholdMeters) {
                if (best == null || proj.distanceMeters < best.distanceMeters) best = proj
            } else if (best != null) {
                break // salimos de la primera zona cercana
            }
        }
        return best
    }

    /** Lo que queda de ruta a partir de [from] (que está en el tramo [segment]). */
    fun remainingFrom(points: List<LatLng>, segment: Int, from: LatLng): List<LatLng> =
        buildList {
            add(from)
            for (i in segment + 1 until points.size) add(points[i])
        }
}
