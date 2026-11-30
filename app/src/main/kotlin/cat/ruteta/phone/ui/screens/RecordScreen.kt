package cat.ruteta.phone.ui.screens

import android.content.res.Configuration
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.TrackingStatus
import cat.ruteta.phone.recording.RecorderState
import cat.ruteta.phone.ui.components.ActivityType
import cat.ruteta.phone.ui.components.HikerIcon
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.theme.PurplePrimary
import cat.ruteta.phone.ui.theme.RutetaTheme
import kotlin.math.roundToInt

@Composable
fun RecordScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onClose: () -> Unit = {},
    onStartRecording: (ActivityType) -> Unit = {},
    recorderState: RecorderState = RecorderState.Idle,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onStop: () -> Unit = {},
) {
    val trackingStatus by GpsTrackingManager.status.collectAsStateWithLifecycle()
    val lastLocation by GpsTrackingManager.lastLocation.collectAsStateWithLifecycle()
    val accuracy = lastLocation?.takeIf { it.hasAccuracy() }?.accuracy
    val isTracking = trackingStatus == TrackingStatus.Tracking
    val isGpsAccurate = isTracking && lastLocation?.let(GpsTrackingManager::isAccurate) == true
    val gpsLabel = when {
        trackingStatus is TrackingStatus.Error -> "GPS no disponible"
        !isTracking -> "GPS inactivo"
        accuracy == null -> "Buscando señal GPS"
        isGpsAccurate -> "GPS preciso · ±${accuracy.roundToInt()} m"
        else -> "GPS impreciso · ±${accuracy.roundToInt()} m"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101213)),
    ) {
        // 1. MAPA DE FONDO CON UBICACIÓN GPS EN VIVO
        MapScreen(
            modifier = Modifier.fillMaxSize(),
            showTopBar = false,
            enableWaypointSelection = false,
        )

        // 2. BARRAS FLOTANTES DE CABECERA (X, estado GPS, Layers)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Botón Salir / Cerrar 'X'
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF541F77) else PurpleDarkPill),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Indicador de precisión de la última posición recibida
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = if (isDark) Color(0xFF1E212B).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, if (isDark) Color(0xFF2E3340) else Color(0xFFE2E8F0)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isGpsAccurate) Color(0xFFA3E635) else Color(0xFFF59E0B)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = gpsLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isDark) Color.White else Color(0xFF1E293B),
                    )
                }
            }

            // Botón Capas de mapa
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF541F77) else PurpleDarkPill),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = { }) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Capas del mapa",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 3. PANEL INFERIOR DE GRABACIÓN ("Panel de grabación")
        val panelBg = if (isDark) Color(0xFF141618) else LightCardBackground
        val panelBorder = if (isDark) DarkCardBorder else LightCardBorder

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = panelBg,
            border = BorderStroke(1.dp, panelBorder),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Barra tirador del panel
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF383D43) else Color(0xFFC5BCAC)),
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (recorderState != RecorderState.Idle) {
                    RecordingControls(
                        isPaused = recorderState is RecorderState.Paused,
                        isDark = isDark,
                        onPause = onPause,
                        onResume = onResume,
                        onStop = onStop,
                    )
                } else {
                // Opción 1: Carrera
                ActivityRecordOptionCard(
                    title = "Carrera",
                    activityType = ActivityType.CARRERA,
                    isDark = isDark,
                    onClick = { onStartRecording(ActivityType.CARRERA) },
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Opción 2: Excursión
                ActivityRecordOptionCard(
                    title = "Excursión",
                    activityType = ActivityType.EXCURSION,
                    isDark = isDark,
                    onClick = { onStartRecording(ActivityType.EXCURSION) },
                )
                }
            }
        }
    }
}

/** Controles mientras hay una actividad abierta: Pausar/Reanudar y Parar. */
@Composable
fun RecordingControls(
    isPaused: Boolean,
    isDark: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val primary = if (isDark) DarkPurplePrimary else PurplePrimary

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (isPaused) "En pausa" else "Grabando",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color.White else Color(0xFF1E293B),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecordingControlButton(
                icon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = if (isPaused) "Reanudar" else "Pausar",
                background = primary,
                onClick = if (isPaused) onResume else onPause,
            )
            RecordingControlButton(
                icon = Icons.Default.Stop,
                contentDescription = "Parar",
                background = Color(0xFFDC2626),
                onClick = onStop,
            )
        }
    }
}

@Composable
private fun RecordingControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    background: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
fun ActivityRecordOptionCard(
    title: String,
    activityType: ActivityType,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val playButtonBg = if (isDark) DarkPurplePrimary else PurplePrimary

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1E2B)),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(0xFF2C2F42)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2D40)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (activityType == ActivityType.CARRERA) {
                        RunnerIcon(
                            tint = Color(0xFFA855F7),
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        HikerIcon(
                            tint = Color(0xFFA855F7),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            // Botón Circular Play
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(playButtonBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Iniciar $title",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Preview(name = "Record Screen Light Preview", showBackground = true)
@Composable
fun RecordScreenLightPreview() {
    RutetaTheme(darkTheme = false) {
        RecordScreen(isDark = false)
    }
}

@Preview(
    name = "Record Screen Dark Preview",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun RecordScreenDarkPreview() {
    RutetaTheme(darkTheme = true) {
        RecordScreen(isDark = true)
    }
}
