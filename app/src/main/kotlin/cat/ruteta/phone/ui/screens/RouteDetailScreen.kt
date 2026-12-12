package cat.ruteta.phone.ui.screens

import androidx.compose.ui.res.stringResource
import cat.ruteta.phone.R

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.ui.components.SeccionPuntosInteres
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.routes.generateElevationProfile
import kotlinx.coroutines.launch
import cat.ruteta.phone.routes.toDetail
import cat.ruteta.phone.ui.components.RouteMapSnippet
import cat.ruteta.phone.ui.components.PortadaRuta
import cat.ruteta.phone.data.fotos.Portadas
import androidx.compose.runtime.collectAsState
import cat.ruteta.phone.ui.components.RouteSketch
import cat.ruteta.phone.ui.theme.DarkCardBackground
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.MapRouteDark
import cat.ruteta.phone.ui.theme.MapRouteLight
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.theme.RutetaTheme
import kotlin.math.roundToInt

/**
 * Pantalla de una ruta: resumen (distancia, desnivel, tiempo, perfil) y botón para MARCARLA
 * en el mapa. La ruta marcada se dibuja en las pestañas Mapas y Grabar.
 *
 * Se abre encima de Buscar / Perfil (estado local), así no hace falta tocar MainScaffold.
 */
@Composable
fun RouteDetailScreen(
    route: RouteDetail,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onNavigateToRecord: (() -> Unit)? = null,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected by RouteSelectionManager.selected.collectAsStateWithLifecycle()
    val isMarked = selected?.id == route.id
    val accent = if (isDark) DarkPurplePrimary else PurpleDarkPill
    val routeColor = if (isDark) MapRouteDark else MapRouteLight
    // Foto de portada elegida entre las de los waypoints (solo rutas guardadas en la API).
    val portadas by Portadas.observe(LocalContext.current).collectAsState()
    val urlPortada = PoiOwner.forRouteId(route.id)?.let { Portadas.urlEn(portadas, it) }

    val elevationValues = remember(route) {
        if (route.elevationProfile.size >= 2) route.elevationProfile
        else {
            val gain = route.elevation.filter { it.isDigit() }.toDoubleOrNull() ?: 50.0
            generateElevationProfile(route.points, gain)
        }
    }

    var currentIsPublic by remember(route.id, route.isPublic) { mutableStateOf(route.isPublic) }
    var changingVisibility by remember(route.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Vista previa del trazado con botón de volver y botón de eliminar
        Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
            // Portada: mapa con el trazado y, deslizando, la foto de portada si se ha elegido.
            PortadaRuta(
                points = route.points,
                routeColor = routeColor,
                urlPortada = urlPortada,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            )
            Box(
                modifier = Modifier
                    .padding(16.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (route.isMine) {
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .align(Alignment.TopEnd),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = {
                        scope.launch {
                            try {
                                SavedRouteRepository.create(context).deleteRoute(route.id)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(context, "No s'ha pogut eliminar la ruta. Torna-ho a provar.", android.widget.Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            if (isMarked) {
                                RouteSelectionManager.clear(context)
                            }
                            android.widget.Toast.makeText(context, "Ruta eliminada", android.widget.Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar ruta",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Contenido desplazable
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = route.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.15f)) {
                    Text(
                        text = route.difficulty,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            cat.ruteta.phone.ui.components.RouteVisibilityControl(route.id)
            Spacer(Modifier.height(18.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricItem(title = stringResource(R.string.metric_distance), value = route.distance)
                MetricItem(title = stringResource(R.string.metric_elevation), value = route.elevation)
                MetricItem(title = stringResource(R.string.metric_estimated_time), value = route.duration)
            }

            Spacer(Modifier.height(16.dp))

            // Visibilidad y botón de publicar ruta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Visibilitat: ",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (currentIsPublic) Color(0xFF4CAF50).copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f),
                    ) {
                        Text(
                            text = if (currentIsPublic) "Pública" else "Privada",
                            color = if (currentIsPublic) Color(0xFF2E7D32) else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                if (route.isMine && PoiOwner.forRouteId(route.id) != null) {
                    OutlinedButton(
                        enabled = !changingVisibility,
                        onClick = {
                            scope.launch {
                                changingVisibility = true
                                val nueva = !currentIsPublic
                                val mensaje = try {
                                    SavedRouteRepository.create(context).setRoutePublicStatus(route.id, nueva)
                                    currentIsPublic = nueva
                                    if (nueva) "Ruta publicada correctament!" else "La ruta torna a ser privada."
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    "No s'ha pogut canviar la visibilitat. Torna-ho a provar."
                                } finally {
                                    changingVisibility = false
                                }
                                android.widget.Toast.makeText(context, mensaje, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, accent),
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentIsPublic) "Fer privada" else "Publicar ruta", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Perfil d'elevació",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(10.dp))
            ElevationProfile(
                values = elevationValues,
                lineColor = accent,
                modifier = Modifier.fillMaxWidth().height(110.dp),
            )
            if (elevationValues.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Mín. ${elevationValues.min().roundToInt()} m · " +
                        "Màx. ${elevationValues.max().roundToInt()} m",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Descripció",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = route.description,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            )

            // Solo las rutas guardadas en la API pueden tener puntos de interés; las de muestra no.
            PoiOwner.forRouteId(route.id)?.let { owner ->
                Spacer(Modifier.height(24.dp))
                SeccionPuntosInteres(
                    owner = owner,
                    posicionPorDefecto = route.points.firstOrNull(),
                    puedeAnadir = route.isMine,
                )
            }
        }

        // Barra inferior con la acción principal
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (isDark) DarkCardBackground else LightCardBackground,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                if (!isMarked) {
                    Button(
                        onClick = {
                            RouteSelectionManager.select(route, context)
                            onNavigateToRecord?.invoke()
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Iniciar ruta",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White,
                        )
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.weight(1f).height(56.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = Color(0xFF16A34A),
                                disabledContentColor = Color.White,
                            ),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Ruta fixada!", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { RouteSelectionManager.clear(context) },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text("Treure del mapa", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isMarked) "Ruta fixada a la pestanya Gravar." else "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }
    }
}

/** Gráfico de área con la altitud a lo largo de la ruta. */
@Composable
fun ElevationProfile(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(12.dp))) {
        if (values.size < 2) return@Canvas
        val minV = values.min()
        val range = (values.max() - minV).coerceAtLeast(1f)
        val pad = 8.dp.toPx()
        val h = size.height - 2 * pad
        fun point(i: Int) = Offset(
            x = size.width * i / (values.size - 1),
            y = pad + h * (1 - (values[i] - minV) / range),
        )

        val line = Path().apply {
            values.indices.forEach { i ->
                val p = point(i)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(
            path = area,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0.02f)),
            ),
        )
        drawPath(
            path = line,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Tarjeta flotante del mapa: muestra la ruta marcada y permite quitarla. */
@Composable
fun MarkedRouteCard(
    route: RouteDetail,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Place,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = route.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${route.distance} · ${route.elevation} · ${route.duration}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Quitar ruta del mapa",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun previewRouteDetail() = RouteDetail(
    id = "preview-route",
    title = "Volta pel bosc de Bellver",
    distance = "3,4 km",
    elevation = "+110 m",
    duration = "45 min",
    difficulty = "Moderada",
    description = "Ruta de previsualització",
    points = listOf(cat.ruteta.phone.routes.LatLng(39.563, 2.619),
        cat.ruteta.phone.routes.LatLng(39.566, 2.622)),
    elevationProfile = listOf(80f, 110f),
)

@Preview(name = "Ruta · claro", showBackground = true)
@Composable
fun RouteDetailLightPreview() {
    RutetaTheme(darkTheme = false) {
        RouteDetailScreen(route = previewRouteDetail(), onBack = {}, isDark = false)
    }
}

@Preview(name = "Ruta · oscuro", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun RouteDetailDarkPreview() {
    RutetaTheme(darkTheme = true) {
        RouteDetailScreen(route = previewRouteDetail(), onBack = {}, isDark = true)
    }
}
