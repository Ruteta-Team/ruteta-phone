package cat.ruteta.phone.ui.screens

import androidx.compose.ui.res.stringResource
import cat.ruteta.phone.R

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.record.ActivitySummary
import kotlin.math.roundToInt
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.components.CyclistIcon
import cat.ruteta.phone.ui.components.WalkerIcon
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.theme.DarkCardBackground
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.MapRouteDark
import cat.ruteta.phone.ui.theme.MapRouteLight
import cat.ruteta.phone.ui.theme.PurpleDarkPill

/**
 * Resumen de una actividad en una hoja inferior: al pulsar una tarjeta del Feed (o del Perfil)
 * sale "un poco" (media pantalla) y se puede arrastrar hacia arriba para verla entera.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySummarySheet(
    summary: ActivitySummary,
    onDismiss: () -> Unit,
    isDark: Boolean = isSystemInDarkTheme(),
    headerActions: (@Composable () -> Unit)? = null,
    extraContentAboveSplits: (@Composable () -> Unit)? = null,
    // Acción a la derecha de la distancia (p. ej. el botón ▶ para volver a hacer la actividad).
    distanceAction: (@Composable () -> Unit)? = null,
    mapLoading: Boolean = false,
    mapFailed: Boolean = false,
    onRetryMap: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        containerColor = if (isDark) DarkCardBackground else LightCardBackground,
    ) {
        ActivitySummaryContent(
            summary = summary,
            isDark = isDark,
            headerActions = headerActions,
            extraContentAboveSplits = extraContentAboveSplits,
            distanceAction = distanceAction,
            mapLoading = mapLoading,
            mapFailed = mapFailed,
            onRetryMap = onRetryMap,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        )
    }
}

/** Contenido del resumen. Se reutiliza en la hoja del Feed y en la pantalla final de grabación. */
@Composable
fun ActivitySummaryContent(
    summary: ActivitySummary,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    headerActions: (@Composable () -> Unit)? = null,
    extraContentAboveSplits: (@Composable () -> Unit)? = null,
    distanceAction: (@Composable () -> Unit)? = null,
    mapLoading: Boolean = false,
    mapFailed: Boolean = false,
    onRetryMap: () -> Unit = {},
) {
    val pillBg = if (isDark) DarkPurplePrimary else PurpleDarkPill
    val routeColor = if (isDark) MapRouteDark else MapRouteLight

    Column(modifier = modifier.fillMaxWidth()) {
        // Cabecera: icono de tipo + título + autor y fecha
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(pillBg),
                contentAlignment = Alignment.Center,
            ) {
                if (summary.type == ActivityType.RUNNING) {
                    RunnerIcon(tint = Color.White, modifier = Modifier.size(26.dp))
                } else if (summary.type == ActivityType.WALKING){
                    WalkerIcon(tint = Color.White, modifier = Modifier.size(26.dp))
                } else {
                    CyclistIcon(tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${summary.authorName} · ${summary.whenLabel}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
            if (headerActions != null) {
                headerActions()
            }
        }

        Spacer(Modifier.height(16.dp))

        // Mapa real amb el traçat de l'activitat, sense recorreguts de mostra.
        if (summary.points.size >= 2) {
            cat.ruteta.phone.ui.components.RouteMapSnippet(
                points = summary.points,
                routeColor = routeColor,
                modifier = Modifier.fillMaxWidth().height(170.dp),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().height(170.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    mapLoading -> androidx.compose.material3.CircularProgressIndicator()
                    mapFailed -> androidx.compose.material3.TextButton(onClick = onRetryMap) { Text("Tornar a carregar el mapa") }
                    else -> Text("Sense traçat GPS", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Distancia destacada y, a su derecha, la acción opcional (botón ▶)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.metric_distance),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
                Text(
                    text = summary.distance,
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (distanceAction != null) {
                distanceAction()
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryStat(stringResource(R.string.metric_total_time), summary.duration, Icons.Default.Timer, pillBg, Modifier.weight(1f))
            SummaryStat(stringResource(R.string.metric_average_pace), summary.pace, Icons.Default.Speed, pillBg, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryStat(stringResource(R.string.metric_elevation), summary.elevation, Icons.Default.Terrain, pillBg, Modifier.weight(1f))
            SummaryStat(stringResource(R.string.metric_calories), summary.calories, Icons.Default.LocalFireDepartment, pillBg, Modifier.weight(1f))
        }

        // Puntos de interés u otros contenidos extra situados justo encima de los parciales
        if (extraContentAboveSplits != null) {
            Spacer(Modifier.height(24.dp))
            extraContentAboveSplits()
        }

        // Parciales por kilómetro
        if (summary.splits.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            var splitsExpanded by rememberSaveable(summary.id) { mutableStateOf(true) }
            androidx.compose.material3.TextButton(
                onClick = { splitsExpanded = !splitsExpanded },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Parcials",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                )
                Icon(
                    imageVector = if (splitsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (splitsExpanded) "Amagar parcials" else "Mostrar parcials",
                )
            }
            if (splitsExpanded) {
            Spacer(Modifier.height(10.dp))
            summary.splits.forEach { split ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${split.km}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.width(28.dp),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(split.fraction.coerceIn(0.05f, 1f))
                                .clip(CircleShape)
                                .background(pillBg),
                        )
                    }
                    Text(
                        text = split.pace,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                        modifier = Modifier.width(84.dp).padding(start = 12.dp),
                    )
                }
            }
        }

        }

        // Gráfico de pulso cardíaco (debajo de los parciales)
        if (summary.heartRateSamples.isNotEmpty() || summary.averageHeartRate != null || summary.maxHeartRate != null) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Pols cardíac",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (summary.heartRateSamples.isNotEmpty()) {
                HeartRateGraph(samples = summary.heartRateSamples, isDark = isDark)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    summary.averageHeartRate?.let {
                        HeartStatItem(label = "Mitjana", value = "$it ppm", isDark = isDark, highlight = true)
                    }
                    summary.maxHeartRate?.let {
                        HeartStatItem(label = "Màxim", value = "$it ppm", isDark = isDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )
            Text(
                text = value,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/**
 * Pantalla a pantalla completa que sale al pulsar FINALIZAR en la grabación:
 * revisar el resumen y elegir si se guarda o se descarta.
 */
@Composable
fun FinishedActivityScreen(
    summary: ActivitySummary,
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onSave: () -> Unit = {},
    onDiscard: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = "Resum de l'activitat",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(16.dp))

        ActivitySummaryContent(
            summary = summary,
            isDark = isDark,
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        )

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text("DESCARTAR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text("GUARDAR", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

/**
 * Gráfico interactivo de pulso cardíaco que muestra la curva del ritmo cardíaco (ppm).
 * Al pulsar o arrastrar sobre el gráfico, destaca la pulsación en el instante seleccionado.
 */
@Composable
fun HeartRateGraph(
    samples: List<Int>,
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    lineColor: Color = Color(0xFFE53935),
) {
    if (samples.isEmpty()) return

    val minBpm = samples.minOrNull() ?: return
    val maxBpm = samples.maxOrNull() ?: return
    val avgBpm = samples.average().roundToInt()

    var selectedIndex by remember(samples) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            HeartStatItem(label = "Mínim", value = "$minBpm ppm", isDark = isDark)
            HeartStatItem(label = "Mitjana", value = "$avgBpm ppm", isDark = isDark, highlight = true)
            HeartStatItem(label = "Màxim", value = "$maxBpm ppm", isDark = isDark)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .pointerInput(samples) {
                    detectTapGestures(
                        onPress = { offset ->
                            val width = size.width
                            if (width > 0) {
                                val index = ((offset.x / width) * (samples.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, samples.size - 1)
                                selectedIndex = index
                            }
                        }
                    )
                }
                .pointerInput(samples) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val width = size.width
                            if (width > 0) {
                                val index = ((offset.x / width) * (samples.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, samples.size - 1)
                                selectedIndex = index
                            }
                        },
                        onDragEnd = { selectedIndex = null },
                        onDragCancel = { selectedIndex = null },
                        onDrag = { change, _ ->
                            val width = size.width
                            if (width > 0) {
                                val index = ((change.position.x / width) * (samples.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, samples.size - 1)
                                selectedIndex = index
                            }
                        }
                    )
                }
        ) {
            val gridColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val bpmRange = (maxBpm - minBpm).coerceAtLeast(10).toFloat()

                // Líneas guía horizontales para max, avg y min
                val yMax = 10.dp.toPx()
                val yAvg = height / 2f
                val yMin = height - 10.dp.toPx()

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                drawLine(gridColor, Offset(0f, yMax), Offset(width, yMax), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
                drawLine(gridColor, Offset(0f, yAvg), Offset(width, yAvg), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
                drawLine(gridColor, Offset(0f, yMin), Offset(width, yMin), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)

                // Coordenadas de los puntos del gráfico
                val points = samples.mapIndexed { index, bpm ->
                    val x = (index.toFloat() / (samples.size - 1).coerceAtLeast(1)) * width
                    val normalizedY = (bpm - minBpm).toFloat() / bpmRange
                    val y = height - (normalizedY * (height - 24.dp.toPx()) + 12.dp.toPx())
                    Offset(x, y)
                }

                if (points.size >= 2) {
                    val path = Path()
                    val fillPath = Path()

                    path.moveTo(points.first().x, points.first().y)
                    fillPath.moveTo(points.first().x, height)
                    fillPath.lineTo(points.first().x, points.first().y)

                    for (i in 0 until points.size - 1) {
                        val p1 = points[i]
                        val p2 = points[i + 1]
                        val cx = (p1.x + p2.x) / 2f
                        path.cubicTo(cx, p1.y, cx, p2.y, p2.x, p2.y)
                        fillPath.cubicTo(cx, p1.y, cx, p2.y, p2.x, p2.y)
                    }

                    fillPath.lineTo(points.last().x, height)
                    fillPath.close()

                    // Relleno degradado
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0.0f))
                        )
                    )

                    // Línea del trazo
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Indicador táctil del punto seleccionado
                selectedIndex?.let { idx ->
                    if (idx in points.indices) {
                        val point = points[idx]
                        drawLine(
                            color = lineColor.copy(alpha = 0.4f),
                            start = Offset(point.x, 0f),
                            end = Offset(point.x, height),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 6.dp.toPx(),
                            center = point
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.dp.toPx(),
                            center = point
                        )
                    }
                }
            }

            // Etiqueta flotante con las ppm del punto seleccionado
            selectedIndex?.let { idx ->
                if (idx in samples.indices) {
                    val bpm = samples[idx]
                    Surface(
                        color = lineColor,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Text(
                            text = "$bpm ppm",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeartStatItem(
    label: String,
    value: String,
    isDark: Boolean,
    highlight: Boolean = false,
) {
    val activeColor = if (highlight) Color(0xFFE53935) else MaterialTheme.colorScheme.onBackground
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = activeColor,
        )
    }
}


/**
 * Botón circular para volver a hacer una actividad: círculo lila con el ▶ en oscuro, el mismo
 * en el tema claro y en el oscuro. Va a la derecha de la distancia en el resumen.
 */
@Composable
fun RepetirActividadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(52.dp),
        shape = CircleShape,
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = cat.ruteta.phone.ui.theme.DarkPurplePrimary,
            contentColor = cat.ruteta.phone.ui.theme.DarkBackground,
        ),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Tornar a fer-la",
            modifier = Modifier.size(32.dp),
        )
    }
}
