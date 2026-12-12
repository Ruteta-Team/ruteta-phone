package cat.ruteta.phone.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.routes.RouteSelectionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Menú ⋮ de una ruta propia, igual que el de las actividades. Está en el detalle de la ruta y en
 * su tarjeta de Perfil > Rutes. Opciones:
 *  - «Publicar» / «Fer privada», según la visibilidad actual (SavedRouteRepository.setRoutePublicStatus,
 *    PATCH /api/v1/routes/{id} con isPublic). Una ruta que solo está en el móvil se sube al publicarla.
 *  - «Canviar el nom» (SavedRouteRepository.renameRoute, PATCH /api/v1/routes/{id} con title).
 *  - «Esborrar la ruta», con confirmación (SavedRouteRepository.deleteRoute).
 *
 * Los cambios se guardan en Room, así que la lista del perfil se actualiza sola. Los resultados y
 * los errores se avisan con un Toast; sin conexión se dice claramente.
 *
 * @param onRenamed nombre nuevo, para las pantallas que lo muestran sin observar Room.
 * @param onPublicChanged visibilidad nueva, igual.
 * @param onDeleted después de borrarla (por ejemplo, para cerrar el detalle).
 */
@Composable
fun MenuRuta(
    routeId: String,
    title: String,
    isPublic: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onRenamed: (String) -> Unit = {},
    onPublicChanged: (Boolean) -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { SavedRouteRepository.create(context) }
    var showMenu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun avisar(texto: String) = Toast.makeText(context, texto, Toast.LENGTH_SHORT).show()

    /** Ejecuta una acción con el texto de éxito o el de error que toque. */
    fun accion(sinRed: String, error: String, bloque: suspend () -> String) {
        scope.launch {
            busy = true
            val mensaje = try {
                bloque()
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                sinRed
            } catch (_: Exception) {
                error
            } finally {
                busy = false
            }
            avisar(mensaje)
        }
    }

    Box(modifier = modifier) {
        IconButton(onClick = { showMenu = true }, enabled = !busy) {
            Icon(Icons.Default.MoreVert, contentDescription = "Més opcions", tint = tint)
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text(if (isPublic) "Fer privada" else "Publicar") },
                onClick = {
                    showMenu = false
                    val nueva = !isPublic
                    accion(
                        sinRed = "Cal connexió per canviar la visibilitat de la ruta.",
                        error = "No s'ha pogut canviar la visibilitat. Torna-ho a provar.",
                    ) {
                        val confirmed = repo.setRoutePublicStatus(routeId, nueva)
                        onPublicChanged(confirmed)
                        if (confirmed) "Ruta publicada." else "La ruta ara és privada."
                    }
                },
            )
            DropdownMenuItem(
                text = { Text("Canviar el nom") },
                onClick = {
                    showMenu = false
                    showRename = true
                },
            )
            DropdownMenuItem(
                text = { Text("Esborrar la ruta", color = MaterialTheme.colorScheme.error) },
                onClick = {
                    showMenu = false
                    showDelete = true
                },
            )
        }
    }

    if (showRename) {
        var nuevo by remember { mutableStateOf(title) }
        val valid = nuevo.isNotBlank() && nuevo.trim().length <= 100
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Canviar el nom") },
            text = {
                OutlinedTextField(
                    value = nuevo,
                    onValueChange = { nuevo = it.take(100) },
                    label = { Text("Nom de la ruta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        showRename = false
                        accion(
                            sinRed = "Cal connexió per canviar el nom de la ruta.",
                            error = "No s'ha pogut canviar el nom. Torna-ho a provar.",
                        ) {
                            onRenamed(repo.renameRoute(routeId, nuevo))
                            "Nom canviat."
                        }
                    },
                ) { Text("Desar") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel·lar") } },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Esborrar la ruta") },
            text = { Text("S'esborrarà «$title» del teu compte i d'aquest mòbil. No es pot desfer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        accion(
                            sinRed = "No s'ha pogut esborrar la ruta. Torna-ho a provar.",
                            error = "No s'ha pogut esborrar la ruta. Torna-ho a provar.",
                        ) {
                            repo.deleteRoute(routeId)
                            // Si era la ruta marcada para hacer, se desmarca.
                            if (RouteSelectionManager.selected.value?.id == routeId) {
                                RouteSelectionManager.clear(context)
                            }
                            onDeleted()
                            "Ruta esborrada."
                        }
                    },
                ) { Text("Esborrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel·lar") } },
        )
    }
}
