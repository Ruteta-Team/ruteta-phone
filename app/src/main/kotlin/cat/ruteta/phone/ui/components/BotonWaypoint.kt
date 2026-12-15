package cat.ruteta.phone.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.waypoints.WaypointRepository
import cat.ruteta.phone.gps.ubicacionPrecisa
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Botón «Waypoint» de la pantalla de grabación, como en Wikiloc: marca un punto de interés en
 * la posición GPS de ese momento, con un nombre y, si se quiere, una foto.
 *
 * La posición se toma al pulsar el botón (no al guardar), para que el punto quede donde estaba
 * el usuario aunque tarde un rato en escribir el nombre o en hacer la foto. El waypoint se
 * guarda en el móvil (WaypointRepository) y se sube solo cuando la actividad está en el servidor.
 *
 * Sirve para cualquier tipo de actividad: solo necesita el id de la actividad que se graba.
 *
 * @param activityId actividad que se está grabando; si es null, el botón no se muestra.
 */
@Composable
fun BotonWaypoint(
    activityId: String?,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    if (activityId == null) return
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    // En las previsualizaciones de Android Studio no hay base de datos.
    val repo = remember(context) { if (inPreview) null else WaypointRepository(context) }
    val total by remember(repo, activityId) { repo?.observeCount(activityId) ?: flowOf(0) }.collectAsState(initial = 0)

    // Posición capturada al pulsar el botón; mientras no es null, el diálogo está abierto.
    var posicion by rememberSaveable { mutableStateOf<DoubleArray?>(null) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var descripcion by rememberSaveable { mutableStateOf("") }
    // La foto elegida se guarda como texto para no perderla si Android cierra la app con la cámara.
    var foto by rememberSaveable { mutableStateOf<String?>(null) }
    var mostrarSelector by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    // Mientras se espera una posición GPS precisa para el waypoint.
    var buscando by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = {
            // Posición precisa (≤ 25 m) y reciente; si no hay, se espera hasta 10 s a una nueva.
            buscando = true
            scope.launch {
                try {
                    val actual = ubicacionPrecisa(context)
                    if (actual == null) {
                        Toast.makeText(context, "Encara no hi ha prou senyal GPS. Torna-ho a provar.", Toast.LENGTH_SHORT).show()
                    } else {
                        posicion = doubleArrayOf(actual.latitude, actual.longitude)
                        nombre = "Waypoint ${total + 1}"
                        descripcion = ""
                        foto = null
                    }
                } finally {
                    buscando = false
                }
            }
        },
        enabled = !buscando,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Icon(Icons.Default.AddLocationAlt, contentDescription = null, tint = accent)
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                buscando -> "Buscant la posició…"
                total == 0 -> "Afegir waypoint"
                else -> "Afegir waypoint ($total)"
            },
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }

    val punto = posicion
    if (punto != null) {
        AlertDialog(
            onDismissRequest = { if (!guardando) posicion = null },
            title = { Text("Nou waypoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Es desarà al punt on eres en prémer el botó i es pujarà amb l'activitat.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it.take(MAX_NOMBRE) },
                        label = { Text("Nom") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = descripcion,
                        onValueChange = { descripcion = it.take(MAX_DESCRIPCION) },
                        label = { Text("Descripció (opcional)") },
                    )
                    // Foto opcional: cámara o galería, con la misma hoja que el resto de la app.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { mostrarSelector = true }, enabled = !guardando) {
                            Icon(
                                if (foto == null) Icons.Default.AddAPhoto else Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (foto == null) "Afegir una foto" else "Foto afegida (canviar)")
                        }
                        if (foto != null) {
                            TextButton(onClick = { foto = null }, enabled = !guardando) { Text("Treure") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nombre.isNotBlank() && !guardando && repo != null,
                    onClick = {
                        guardando = true
                        scope.launch {
                            try {
                                repo?.add(
                                    activityId = activityId,
                                    name = nombre,
                                    description = descripcion,
                                    latitude = punto[0],
                                    longitude = punto[1],
                                    photo = foto?.let(Uri::parse),
                                )
                                posicion = null
                                Toast.makeText(context, "Waypoint desat", Toast.LENGTH_SHORT).show()
                            } catch (e: ErrorFotos) {
                                // Solo puede fallar al leer la foto: el waypoint no se guarda.
                                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // Por ejemplo, sin espacio en el móvil. No debe cerrar la app mientras graba.
                                Toast.makeText(context, "No s'ha pogut desar el waypoint.", Toast.LENGTH_LONG).show()
                            } finally {
                                guardando = false
                            }
                        }
                    },
                ) { Text(if (guardando) "Desant…" else "Desar") }
            },
            dismissButton = {
                TextButton(onClick = { posicion = null }, enabled = !guardando) { Text("Cancel·lar") }
            },
        )
    }

    // Hoja para hacer la foto o elegirla de la galería. Se registra siempre, porque la foto vuelve
    // cuando la hoja ya se ha cerrado.
    SelectorFoto(
        visible = mostrarSelector,
        titulo = "Foto del waypoint",
        onCerrar = { mostrarSelector = false },
        onFoto = { uri -> foto = uri.toString() },
    )
}

/** Límites de texto razonables para el nombre y la descripción del waypoint. */
private const val MAX_NOMBRE = 80
private const val MAX_DESCRIPCION = 500
