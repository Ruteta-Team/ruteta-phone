package cat.ruteta.phone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.R
import cat.ruteta.phone.data.activities.ActivityEditRepository
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.ui.components.SeccionPuntosInteres
import cat.ruteta.phone.ui.util.Fmt
import kotlinx.coroutines.launch

/** Largo máximo del título de una actividad (lo mismo que admite la API). */
private const val TITULO_MAXIMO = 100

/**
 * Una actividad subida, con sus puntos de interés y sus fotos. Se abre encima del perfil, igual
 * que la pantalla de una ruta. Los puntos nuevos se ponen en la ubicación actual: el resumen de la
 * actividad no trae su recorrido.
 *
 * El menú de más opciones (⋮) deja cambiarle el nombre (RX-02) y borrarla (RX-07).
 *
 * @param onChanged se llama con la actividad ya renombrada, para actualizar el listado del perfil.
 * @param onDeleted se llama cuando se ha borrado: hay que cerrar la pantalla y recargar el listado.
 */
@Composable
fun ActivityPoisScreen(
    activity: RemoteActivitySummary,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onChanged: (RemoteActivitySummary) -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val repo = remember(context) { ActivityEditRepository(context) }
    val scope = rememberCoroutineScope()

    // La actividad que se muestra: cambia al renombrarla, sin esperar a que se recargue el perfil.
    var current by remember(activity.id) { mutableStateOf(activity) }
    var showMenu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    /** Ejecuta un cambio mostrando que se está haciendo y, si falla, el motivo. */
    fun action(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (e: ErrorFotos) {
                error = e.message
            } finally {
                busy = false
            }
        }
    }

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
                    text = current.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = Fmt.activityDate(current.startedAt),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }, enabled = !busy) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Més opcions")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Canviar el nom") },
                        onClick = {
                            showMenu = false
                            showRename = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Esborrar l'activitat", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            showDelete = true
                        },
                    )
                }
            }
        }

        if (busy) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricColumn(stringResource(R.string.metric_distance), Fmt.distanceKm(current.distanceMeters.toDouble()))
            MetricColumn(stringResource(R.string.metric_time), Fmt.duration(current.activeDurationSeconds))
            MetricColumn(stringResource(R.string.metric_elevation), Fmt.elevation(current.ascentMeters.toDouble()))
        }

        Spacer(Modifier.height(24.dp))
        SeccionPuntosInteres(owner = PoiOwner.Activity(current.id), posicionPorDefecto = null)
    }

    if (showRename) {
        var newTitle by remember { mutableStateOf(current.title) }
        val valid = newTitle.isNotBlank() && newTitle.trim().length <= TITULO_MAXIMO
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Canviar el nom") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(TITULO_MAXIMO) },
                    label = { Text("Nom de l'activitat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = {
                    showRename = false
                    action {
                        val renamed = repo.rename(current.id, newTitle)
                        current = renamed
                        onChanged(renamed)
                    }
                }) { Text("Desar") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel·lar") } },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Esborrar l'activitat") },
            text = {
                Text("S'esborraran «${current.title}», el seu recorregut, el pols i els punts d'interès amb les seves fotos. No es pot desfer.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    action {
                        repo.delete(current.id)
                        onDeleted()
                    }
                }) { Text("Esborrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel·lar") } },
        )
    }
}
