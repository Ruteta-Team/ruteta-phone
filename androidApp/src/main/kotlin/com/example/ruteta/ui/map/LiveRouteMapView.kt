package com.example.ruteta.ui.map

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ruteta.model.GpsPoint

/**
 * Vista interactiva de mapa en tiempo real para el seguimiento de la ruta con GPS.
 * Dibuja la cuadrícula topográfica, las curvas de nivel, el recorrido (polyline),
 * el punto de inicio y el radar de posición actual en tiempo real.
 */
@Composable
fun LiveRouteMapView(
    points: List<GpsPoint>,
    isTracking: Boolean,
    currentAltitude: Double,
    modifier: Modifier = Modifier,
    onCenterClick: () -> Unit = {}
) {
    // Animación de pulso para el radar GPS del usuario
    val infiniteTransition = rememberInfiniteTransition(label = "gpsRadar")
    val radarRadius by infiniteTransition.animateFloat(
        initialValue = 10f,
        targetValue = 42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarRadius"
    )
    val radarAlpha by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = Color(0xFF1E293B), // Fondo estilo mapa satélite / topográfico oscuro
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        // Lienzo del mapa
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // 1. Dibujar cuadrícula topográfica y curvas de nivel estilizadas
            val gridSpacing = 60f
            val gridColor = Color(0xFF334155).copy(alpha = 0.35f)
            var x = 0f
            while (x < width) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1f
                )
                x += gridSpacing
            }
            var y = 0f
            while (y < height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1f
                )
                y += gridSpacing
            }

            // Curvas de relieve topográfico simuladas
            val contourColor = Color(0xFF475569).copy(alpha = 0.25f)
            val contourPath = Path()
            val numContours = 3
            for (i in 1..numContours) {
                val cy = height * (i * 0.28f)
                contourPath.reset()
                contourPath.moveTo(0f, cy)
                contourPath.cubicTo(
                    width * 0.25f, cy - 40f,
                    width * 0.6f, cy + 50f,
                    width, cy - 20f
                )
                drawPath(
                    path = contourPath,
                    color = contourColor,
                    style = Stroke(
                        width = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                )
            }

            // 2. Si no hay puntos aún, mostrar punto de inicio centrado
            if (points.isEmpty()) {
                val centerOffset = Offset(width / 2f, height / 2f)
                drawCircle(
                    color = Color(0xFF9333EA).copy(alpha = 0.3f),
                    radius = 28f,
                    center = centerOffset
                )
                drawCircle(
                    color = Color(0xFF9333EA),
                    radius = 10f,
                    center = centerOffset
                )
                return@Canvas
            }

            // 3. Normalizar coordenadas GPS a coordenadas de la pantalla
            val minLat = points.minOf { it.latitude }
            val maxLat = points.maxOf { it.latitude }
            val minLng = points.minOf { it.longitude }
            val maxLng = points.maxOf { it.longitude }

            val latSpan = (maxLat - minLat).coerceAtLeast(0.0008)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0008)

            val padding = 70f
            val drawWidth = width - padding * 2
            val drawHeight = height - padding * 2

            fun project(point: GpsPoint): Offset {
                val normX = ((point.longitude - minLng) / lngSpan).toFloat()
                val normY = (1f - ((point.latitude - minLat) / latSpan).toFloat()) // Invertir Y para pantalla
                return Offset(
                    x = padding + normX * drawWidth,
                    y = padding + normY * drawHeight
                )
            }

            // 4. Dibujar la polilínea del recorrido (Polyline)
            val polylinePath = Path()
            val projectedPoints = points.map { project(it) }

            if (projectedPoints.isNotEmpty()) {
                polylinePath.moveTo(projectedPoints.first().x, projectedPoints.first().y)
                for (i in 1 until projectedPoints.size) {
                    val p = projectedPoints[i]
                    polylinePath.lineTo(p.x, p.y)
                }

                // Sombra exterior de la ruta
                drawPath(
                    path = polylinePath,
                    color = Color(0xFFA855F7).copy(alpha = 0.35f),
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Línea principal de la ruta
                drawPath(
                    path = polylinePath,
                    color = Color(0xFFC084FC),
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 5. Punto de inicio (Verde esmeralda con halo)
            val startOffset = projectedPoints.first()
            drawCircle(
                color = Color(0xFF10B981).copy(alpha = 0.3f),
                radius = 16f,
                center = startOffset
            )
            drawCircle(
                color = Color(0xFF10B981),
                radius = 8f,
                center = startOffset
            )
            drawCircle(
                color = Color.White,
                radius = 3.5f,
                center = startOffset
            )

            // 6. Punto actual con animación de radar GPS pulsante
            val currentOffset = projectedPoints.last()
            if (isTracking) {
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = radarAlpha),
                    radius = radarRadius,
                    center = currentOffset
                )
            }
            drawCircle(
                color = Color(0xFF0284C7),
                radius = 11f,
                center = currentOffset
            )
            drawCircle(
                color = Color.White,
                radius = 5f,
                center = currentOffset
            )
        }

        // Overlay superior: Estado del GPS y Altitud
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                color = if (isTracking) Color(0xFF22C55E) else Color(0xFFF59E0B),
                                shape = CircleShape
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isTracking) "GPS Activo (Precisión alta)" else "GPS En espera",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Landscape,
                        contentDescription = null,
                        tint = Color(0xFFA855F7),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${currentAltitude.toInt()} m",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Overlay inferior: Botón para centrar y brújula
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingActionButton(
                onClick = onCenterClick,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                containerColor = Color(0xFF0F172A).copy(alpha = 0.88f),
                contentColor = Color(0xFFC084FC)
            ) {
                Icon(
                    Icons.Default.MyLocation,
                    contentDescription = "Centrar mapa",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
