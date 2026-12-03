package cat.ruteta.phone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import cat.ruteta.phone.routes.LatLng
import kotlin.math.cos
import kotlin.math.min

/**
 * Dibuja un trazado real (lista de coordenadas) encajado en el recuadro, con el mismo estilo
 * que FeedMapSnippet: fondo oscuro, trazo con resplandor, salida blanca y llegada roja.
 */
@Composable
fun RouteSketch(
    points: List<LatLng>,
    routeColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF1B1E2B)),
    ) {
        if (points.size < 2) return@Box
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 24.dp.toPx()
            val minLat = points.minOf { it.lat }
            val maxLat = points.maxOf { it.lat }
            val minLng = points.minOf { it.lng }
            val maxLng = points.maxOf { it.lng }

            // Un grado de longitud mide menos que uno de latitud: lo corregimos para no deformar.
            val lngScale = cos(Math.toRadians((minLat + maxLat) / 2))
            val spanX = ((maxLng - minLng) * lngScale).coerceAtLeast(1e-9)
            val spanY = (maxLat - minLat).coerceAtLeast(1e-9)
            val scale = min((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY)
            val offX = (size.width - spanX * scale) / 2
            val offY = (size.height - spanY * scale) / 2

            fun project(p: LatLng) = Offset(
                x = (offX + (p.lng - minLng) * lngScale * scale).toFloat(),
                y = (size.height - offY - (p.lat - minLat) * scale).toFloat(),
            )

            val path = Path().apply {
                points.forEachIndexed { i, p ->
                    val o = project(p)
                    if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                }
            }
            drawPath(
                path = path,
                color = routeColor.copy(alpha = 0.3f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = routeColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            val start = project(points.first())
            drawCircle(Color.White, radius = 6.dp.toPx(), center = start)
            drawCircle(Color(0xFF1B1E2B), radius = 6.dp.toPx(), center = start, style = Stroke(2.dp.toPx()))
            val end = project(points.last())
            drawCircle(Color(0xFFFF5252), radius = 6.dp.toPx(), center = end)
            drawCircle(Color.White, radius = 6.dp.toPx(), center = end, style = Stroke(2.dp.toPx()))
        }
    }
}
