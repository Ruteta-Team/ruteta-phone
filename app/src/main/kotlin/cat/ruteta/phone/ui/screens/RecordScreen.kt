package cat.ruteta.phone.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.TrackingStatus
import cat.ruteta.phone.record.RecordingManager
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.components.WalkerIcon
import cat.ruteta.phone.ui.components.CyclistIcon
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.PurplePrimary
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.ui.util.Fmt

/**
 * Pestaña Grabar. Según el estado global de [RecordingManager] enseña:
 *  1. elegir actividad (Córrer / Caminar)
 *  2. la actividad realizándose
 *  3. el resumen final para guardar o descartar
 *
 * Las acciones llegan por parámetro (desde MainScaffold, conectadas a ActivityRecorder),
 * así que las previews no graban nada.
 */
@Composable
fun RecordScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onStartRecording: (ActivityType) -> Unit = {},
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onFinish: () -> Unit = {},
    onSave: () -> Unit = {},
    onDiscard: () -> Unit = {},
) {
    val session by RecordingManager.session.collectAsStateWithLifecycle()
    val finished by RecordingManager.finished.collectAsStateWithLifecycle()
    val activeSession = session
    val finishedSummary = finished

    when {
        // El resumen va primero: al finalizar, la actividad sigue abierta (en pausa) hasta guardar o descartar.
        finishedSummary != null -> FinishedActivityScreen(
            summary = finishedSummary,
            modifier = modifier,
            isDark = isDark,
            onSave = onSave,
            onDiscard = onDiscard,
        )
        activeSession != null -> ActiveRecordingScreen(
            session = activeSession,
            modifier = modifier,
            isDark = isDark,
            onPause = onPause,
            onResume = onResume,
            onFinish = onFinish,
        )
        else -> RecordPickerScreen(modifier, isDark, onStartRecording)
    }
}

@Composable
private fun RecordPickerScreen(
    modifier: Modifier,
    isDark: Boolean,
    onStartRecording: (ActivityType) -> Unit,
) {
    val markedRoute by RouteSelectionManager.selected.collectAsStateWithLifecycle()
    val trackingStatus by GpsTrackingManager.status.collectAsStateWithLifecycle()
    val lastLocation by GpsTrackingManager.lastLocation.collectAsStateWithLifecycle()
    val accuracy = lastLocation?.takeIf { it.hasAccuracy() }?.accuracy
    val isTracking = trackingStatus == TrackingStatus.Tracking
    val isGpsAccurate = isTracking && lastLocation?.let(GpsTrackingManager::isAccurate) == true
    val gpsLabel = Fmt.gpsStatusLabel(trackingStatus, isTracking, accuracy, isGpsAccurate)

    var expanded by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101213)),
    ) {
        // 1. MAPA DE FONDO CON UBICACIÓN GPS EN VIVO
        MapScreen(
            modifier = Modifier.fillMaxSize(),
            showTopBar = false,
            enableWaypointSelection = false,
            showMarkedRoute = true,
        )

        // 2. CABECERA FLOTANTE: estado del GPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
        }

        // 3. PANEL INFERIOR DE GRABACIÓN ("Panel de grabación")
        val panelBg = if (isDark) Color(0xFF141618) else LightCardBackground
        val panelBorder = if (isDark) DarkCardBorder else LightCardBorder

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .heightIn(max = (maxHeight - 80.dp).coerceAtLeast(56.dp)),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = panelBg,
            border = BorderStroke(1.5.dp, panelBorder),
        ) {
            Column(
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = expanded,
                    modifier = Modifier.weight(1f, fill = false),
                    enter = expandVertically(expandFrom = Alignment.Bottom),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom),
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                        // Aviso si hay una ruta marcada para realizar con botón para quitar/desmarcar
                        markedRoute?.let { route ->
                            val context = LocalContext.current
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDark) Color(0xFF23272A) else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF383D43) else Color(0xFFCBD5E1)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Ruta guiada activa:",
                                            fontSize = 11.sp,
                                            color = if (isDark) Color.White.copy(alpha = 0.6f) else Color.Gray,
                                        )
                                        Text(
                                            text = route.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) DarkPurplePrimary else PurplePrimary,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { RouteSelectionManager.clear(context) },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    ) {
                                        Text("Treure mapa", color = Color(0xFFFF5252), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        ActivityRecordOptionCard(
                            title = ActivityType.RUNNING.label,
                            activityType = ActivityType.RUNNING,
                            isDark = isDark,
                            onClick = { onStartRecording(ActivityType.RUNNING) },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ActivityRecordOptionCard(
                            title = ActivityType.WALKING.label,
                            activityType = ActivityType.WALKING,
                            isDark = isDark,
                            onClick = { onStartRecording(ActivityType.WALKING) },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ActivityRecordOptionCard(
                            title = ActivityType.CYCLING.label,
                            activityType = ActivityType.CYCLING,
                            isDark = isDark,
                            onClick = { onStartRecording(ActivityType.CYCLING) },
                        )
                    }
                }
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().semantics {
                        stateDescription = if (expanded) "Expandit" else "Contret"
                    },
                ) {
                    Text("Activitats", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = null,
                    )
                }
            }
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
    val cardBg = if (isDark) Color(0xFF1C1E2B) else Color.White
    val cardBorder = if (isDark) Color(0xFF2C2F42) else Color(0xFF111111)
    val iconTint = if (isDark) Color(0xFFB066FF) else Color(0xFF9747FF)
    val playButtonBg = if (isDark) DarkPurplePrimary else Color(0xFF9747FF)
    val textColor = if (isDark) Color.White else Color(0xFF111111)
    val playIconTint = if (isDark) Color.White else Color(0xFF111111)

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(1.5.dp, cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activityType == ActivityType.WALKING) {
                    WalkerIcon(
                        tint = iconTint,
                        modifier = Modifier.size(36.dp),
                    )
                } else if (activityType == ActivityType.RUNNING) {
                     RunnerIcon(
                        tint = iconTint,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    CyclistIcon(
                        tint = iconTint,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                Text(
                    text = title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                )
            }

            // Botón Circular Play
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(playButtonBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Iniciar $title",
                    tint = playIconTint,
                    modifier = Modifier.size(32.dp),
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
