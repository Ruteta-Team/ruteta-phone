package cat.ruteta.phone.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Only server-confirmed visibility is displayed. Foreign routes have no editing control. */
@Composable
fun RouteVisibilityControl(routeId: String) {
    val id = remember(routeId) { routeId.removePrefix("remote_").takeIf { routeId.startsWith("remote_") }?.toLongOrNull() }
        ?: return
    val context = LocalContext.current
    val api = remember(context) { RouteNetworkClient.create(SesionStore(context)) }
    val scope = rememberCoroutineScope()
    var route by remember(id) { mutableStateOf<RemoteSavedRoute?>(null) }
    var busy by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf(false) }
    suspend fun load() {
        try { route = api.getRoute(id).requireRouteBody(); error = false }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = true }
    }
    LaunchedEffect(id) { load() }
    if (error) {
        TextButton(onClick = { scope.launch { load() } }) { Text("Reintentar visibilitat") }
    }
    route?.takeIf { it.isMine }?.let { current ->
        Row {
            Text("Ruta pública", modifier = Modifier.weight(1f))
            Switch(checked = current.isPublic, enabled = !busy, onCheckedChange = { value ->
                scope.launch {
                    busy = true
                    try {
                        route = api.visibility(id, RouteVisibilityRequest(value)).requireRouteBody()
                        error = false
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) {
                        error = true
                        android.widget.Toast.makeText(context, "No s'ha pogut canviar la visibilitat.", android.widget.Toast.LENGTH_LONG).show()
                    } finally { busy = false }
                }
            })
        }
    }
}
