package cat.ruteta.phone.ui.screens

import androidx.compose.ui.res.stringResource
import cat.ruteta.phone.R

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.TrackingStatus
import cat.ruteta.phone.record.RecordingSession
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.components.WalkerIcon
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.components.CyclistIcon
import cat.ruteta.phone.ui.components.BotonWaypoint
import cat.ruteta.phone.recording.ActivityRecorder
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.util.Fmt


/** Pantalla de la actividad realizándose: mapa en vivo + cronómetro, métricas y controles. */
@Composable
fun ActiveRecordingScreen(
    session: RecordingSession,
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onFinish: () -> Unit = {},
) {
    var confirmFinish by remember { mutableStateOf(false) }
    // Actividad que se está grabando, para asociarle los waypoints.
    val activityId by ActivityRecorder.currentActivityId.collectAsStateWithLifecycle()
    // La cámara sigue al usuario mientras graba. Si arrastra el mapa se deja de seguir y sale
    // el botón de centrar para volver a activarlo.
    var siguiendoUbicacion by remember { mutableStateOf(true) }
    // Alto del panel inferior (dp), para que el usuario quede en el centro de la parte visible.
    var altoPanelDp by remember { mutableStateOf(0) }
    val densidad = LocalDensity.current

    val seconds = session.elapsedMs / 1000
    val panelBg = if (isDark) Color(0xFF141618) else LightCardBackground
    val panelBorder = if (isDark) DarkCardBorder else LightCardBorder
    val accent = if (isDark) Color(0xFF9D5BF0) else MaterialTheme.colorScheme.primary
    val kindLabel = session.type.label

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF101213))) {
        // 1. Mapa de fondo con la ubicación en vivo (y la ruta marcada, si hay una)
        MapScreen(
            modifier = Modifier.fillMaxSize(),
            showTopBar = false,
            enableWaypointSelection = false,
            showMarkedRoute = true,
            followMarkedRoute = true,
            followUserLocation = siguiendoUbicacion,
            followBottomInsetDp = altoPanelDp,
            onUserMovedMap = { siguiendoUbicacion = false },
        )

        // Botón de centrar: solo aparece cuando el usuario ha movido el mapa a mano.
        if (!siguiendoUbicacion) {
            SmallFloatingActionButton(
                onClick = { siguiendoUbicacion = true },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 76.dp, start = 16.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Centrar en la meva ubicació")
            }
        }

        // 2. Cabecera flotante: tipo de actividad + estado del GPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = if (isDark) Color(0xFF541F77) else PurpleDarkPill,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (session.type == ActivityType.RUNNING) {
                        RunnerIcon(tint = Color.White, modifier = Modifier.size(20.dp))
                    } else if (session.type == ActivityType.CYCLING) {
                        CyclistIcon(tint = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        WalkerIcon(tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(kindLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            GpsStatusChip(isDark = isDark)
        }

        // 3. Panel inferior con cronómetro, métricas y controles
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .onSizeChanged { altoPanelDp = with(densidad) { it.height.toDp().value.toInt() } },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = panelBg,
            border = BorderStroke(1.dp, panelBorder),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Cronómetro
                Text(
                    text = if (session.isPaused) "Activitat pausada" else stringResource(R.string.metric_time),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (session.isPaused) Color(0xFFF59E0B)
                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
                Text(
                    text = Fmt.duration(seconds),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(Modifier.height(12.dp))

                // Métricas
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LiveMetric(stringResource(R.string.metric_distance), Fmt.distanceKm(session.distanceMeters))
                    if (session.type == ActivityType.CYCLING) {
                        LiveMetric(
                            stringResource(R.string.metric_average_speed),
                            Fmt.averageSpeedFor(session.distanceMeters, seconds),
                        )
                    } else {
                        LiveMetric(stringResource(R.string.metric_pace), Fmt.paceFor(session.distanceMeters, seconds))
                    }
                    LiveMetric(stringResource(R.string.metric_elevation), Fmt.elevation(session.elevationGain))
                }

                Spacer(Modifier.height(16.dp))

                // Waypoint al estilo Wikiloc: disponible en cualquier tipo de actividad, tanto
                // en marcha como en pausa. Se marca en la posición actual.
                BotonWaypoint(activityId = activityId, accent = accent)

                Spacer(Modifier.height(12.dp))

                // Controles: en marcha solo PAUSAR; en pausa REANUDAR + FINALIZAR
                if (!session.isPaused) {
                    Button(
                        onClick = onPause,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("PAUSAR", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onResume,
                            modifier = Modifier.weight(1f).height(64.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Reiniciar", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        }
                        Button(
                            onClick = { confirmFinish = true },
                            modifier = Modifier.weight(1f).height(64.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Finalitzar", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finalitzar l'activitat?") },
            text = { Text("Segur que vols acabar aquesta activitat?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    onFinish()
                }) { Text("Finalitzar", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) {
                    Text("Continuar", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
            },
        )
    }
}

@Composable
private fun LiveMetric(title: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        )
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** Indicador de precisión del GPS (mismo aspecto que el de la pantalla de elegir actividad). */
@Composable
private fun GpsStatusChip(isDark: Boolean) {
    val status by GpsTrackingManager.status.collectAsStateWithLifecycle()
    val last by GpsTrackingManager.lastLocation.collectAsStateWithLifecycle()
    val accuracy = last?.takeIf { it.hasAccuracy() }?.accuracy
    val tracking = status == TrackingStatus.Tracking
    val accurate = tracking && last?.let(GpsTrackingManager::isAccurate) == true
    val label = Fmt.gpsStatusLabel(status, tracking, accuracy, accurate)

    Surface(
        shape = RoundedCornerShape(50.dp),
        color = if (isDark) Color(0xFF1E212B).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF2E3340) else Color(0xFFE2E8F0)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (accurate) Color(0xFFA3E635) else Color(0xFFF59E0B)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (isDark) Color.White else Color(0xFF1E293B),
            )
        }
    }
}
