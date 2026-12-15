package cat.ruteta.phone.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RouteNetworkClient
import cat.ruteta.phone.data.routing.requireRouteBody
import cat.ruteta.phone.data.routing.toSavedEntity
import cat.ruteta.phone.routes.toRouteDetail
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.ui.viewmodel.CommunityRoute
import kotlinx.coroutines.CancellationException
import java.util.Locale

/** Uses the profile card; only visible list items request their real geometry. */
@Composable
internal fun CommunityProfileRouteCard(route: CommunityRoute, isDark: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    val api = remember(context) { RouteNetworkClient.create(SesionStore(context)) }
    var attempt by remember(route.id) { mutableIntStateOf(0) }
    var loading by remember(route.id) { mutableStateOf(true) }
    var failed by remember(route.id) { mutableStateOf(false) }
    var item by remember(route.id) { mutableStateOf<UserRouteItem?>(null) }
    LaunchedEffect(route.id, attempt) {
        if (preview) return@LaunchedEffect
        loading = true
        failed = false
        try {
            val detail = api.getRoute(route.id).requireRouteBody().toSavedEntity().toRouteDetail()
            item = UserRouteItem(detail.id, detail.title, detail.distance, detail.elevation,
                detail.duration, detail.difficulty, detail.points,
                isPublic = detail.isPublic, isMine = detail.isMine)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }
    val previewItem = if (preview) UserRouteItem(
        "preview-community", route.title,
        String.format(Locale.forLanguageTag("ca"), "%.1f km", route.distanceMeters / 1000),
        "+${route.ascentMeters.toInt()} m",
        route.estimatedDurationSeconds?.let { "${it / 60} min" } ?: "No disponible",
        route.difficulty,
        listOf(LatLng(39.563, 2.619), LatLng(39.566, 2.622), LatLng(39.569, 2.618)),
    ) else null
    (previewItem ?: item)?.let {
        UserRouteCard(route = it, isDark = isDark, onClick = onClick, coverPhotoUrl = route.coverPhotoUrl)
    }
    if (!preview && loading && item == null) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(route.title, style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
    if (failed) {
        Text("No s'ha pogut carregar la ruta.", color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { attempt++ }) { Text("Tornar-ho a provar") }
    }
}
