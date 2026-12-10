package cat.ruteta.phone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.R
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.ui.components.SeccionPuntosInteres
import cat.ruteta.phone.ui.util.Fmt

/**
 * Una actividad subida, con sus puntos de interés y sus fotos. Se abre encima del perfil, igual
 * que la pantalla de una ruta. Los puntos nuevos se ponen en la ubicación actual: el resumen de la
 * actividad no trae su recorrido.
 */
@Composable
fun ActivityPoisScreen(
    activity: RemoteActivitySummary,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tornar")
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = Fmt.activityDate(activity.startedAt),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricColumn(stringResource(R.string.metric_distance), Fmt.distanceKm(activity.distanceMeters.toDouble()))
            MetricColumn(stringResource(R.string.metric_time), Fmt.duration(activity.activeDurationSeconds))
            MetricColumn(stringResource(R.string.metric_elevation), Fmt.elevation(activity.ascentMeters.toDouble()))
        }

        Spacer(Modifier.height(24.dp))
        SeccionPuntosInteres(owner = PoiOwner.Activity(activity.id), posicionPorDefecto = null)
    }
}
