package com.example.ruteta.presentation.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ruteta.presentation.components.ActivityMetric
import com.example.ruteta.presentation.viewmodel.TrackingUiState
import com.example.ruteta.ui.map.LiveRouteMapView

@Composable
fun RecordScreen(
    state: TrackingUiState,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onToggleSimulation: () -> Unit,
    onDismissSaveDialog: () -> Unit,
    onConfirmSaveActivity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activityTitleInput by remember { mutableStateOf("Ruta Serra de Tramuntana") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Grabación GPS",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            // Selector modo simulación vs GPS sensor
            FilterChip(
                selected = state.isSimulation,
                onClick = onToggleSimulation,
                label = { Text(if (state.isSimulation) "Simulación GPS" else "GPS Sensor") },
                leadingIcon = {
                    Icon(
                        if (state.isSimulation) Icons.Default.PlayCircleOutline else Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        // Mapa topográfico interactivo en tiempo real con polyline y radar
        LiveRouteMapView(
            points = state.points,
            isTracking = state.isTracking,
            currentAltitude = state.currentAltitude,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        Spacer(Modifier.height(20.dp))

        // Métricas en tiempo real
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(18.dp)
                )
                .padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ActivityMetric(
                "Distancia",
                "%.2f km".format(state.distanceKm)
            )

            val minutes = state.elapsedSeconds / 60
            val seconds = state.elapsedSeconds % 60
            ActivityMetric(
                "Tiempo",
                "%02d:%02d".format(minutes, seconds)
            )

            ActivityMetric(
                "Ritmo",
                "${state.currentPace} /km"
            )

            ActivityMetric(
                "Desnivel",
                "+${state.elevationGainM} m"
            )
        }

        Spacer(Modifier.height(20.dp))

        // Botón principal de control (Iniciar / Parar)
        Button(
            onClick = {
                if (state.isTracking) onStopTracking()
                else onStartTracking()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(18.dp),
            colors = if (state.isTracking) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            }
        ) {
            Icon(
                if (state.isTracking) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = null
            )

            Spacer(Modifier.width(8.dp))

            Text(
                if (state.isTracking) "Finalizar y Guardar" else "Comenzar actividad",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.isTracking) {
            Text(
                "Grabando trayecto GPS en segundo plano...",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }

    // Modal de confirmación para guardar ruta
    if (state.showSaveDialog) {
        Dialog(onDismissRequest = onDismissSaveDialog) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        "¡Actividad completada!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Has recorrido %.2f km en %02d:%02d".format(
                            state.distanceKm,
                            state.elapsedSeconds / 60,
                            state.elapsedSeconds % 60
                        ),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = activityTitleInput,
                        onValueChange = { activityTitleInput = it },
                        label = { Text("Título de la ruta") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = {
                            onConfirmSaveActivity(activityTitleInput)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Publicar en la Comunidad")
                    }

                    Spacer(Modifier.height(8.dp))

                    TextButton(onClick = onDismissSaveDialog) {
                        Text("Descartar actividad", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
