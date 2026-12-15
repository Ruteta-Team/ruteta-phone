package cat.ruteta.phone.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.ui.viewmodel.*

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun NearbyFeedScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean,
    model: NearbyFeedViewModel = viewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var rationale by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf<RouteDetail?>(null) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.refresh()
        else {
            model.permissionDenied()
            if (context.activity()?.let { !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_COARSE_LOCATION) } == true)
                settings = true
        }
    }
    val request: () -> Unit = {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED -> model.refresh()
            context.activity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_COARSE_LOCATION) } == true -> rationale = true
            else -> permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    LaunchedEffect(Unit) {
        if (!initialized) { initialized = true; request() }
    }
    if (rationale) AlertDialog(
        onDismissRequest = { rationale = false },
        title = { Text("Rutes a prop teu") },
        text = { Text("La ubicació aproximada permet trobar rutes que comencen a menys de 25 km.") },
        confirmButton = { TextButton(onClick = { rationale = false; permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) { Text("Continuar") } },
        dismissButton = { TextButton(onClick = { rationale = false }) { Text("Ara no") } },
    )
    if (settings) AlertDialog(
        onDismissRequest = { settings = false },
        text = { Text("Pots permetre la ubicació als ajustos de Ruteta i després actualitzar el feed.") },
        confirmButton = { TextButton(onClick = {
            settings = false
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }) { Text("Obrir ajustos") } },
        dismissButton = { TextButton(onClick = { settings = false }) { Text("Ara no") } },
    )
    Box(modifier.fillMaxSize()) {
        NearbyFeedContent(state, isDark, onRefresh = request, onOpen = { opened = it })
        opened?.let { route -> RouteDetailScreen(route = route, onBack = { opened = null }, isDark = isDark) }
    }
}

/** Stateless feed: edit the shared UserRouteCard to change both profile and feed styling. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun NearbyFeedContent(
    state: NearbyFeedState,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    onOpen: (RouteDetail) -> Unit = {},
) {
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = { if (!state.loading) onRefresh() },
        modifier = modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            FeedHeader(isDark = isDark)
            Spacer(Modifier.height(16.dp))
            Text("Rutes a prop teu · 25 km", style = MaterialTheme.typography.titleMedium)
        }
        state.error?.let { error -> item {
            Text(error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRefresh) { Text("Tornar-ho a provar") }
        } }
        if (!state.loading && state.error == null && state.routes.isEmpty()) item {
            Text("No hi ha rutes públiques que comencin a menys de 25 km.")
        }
        if (state.skipped) item { Text("Algunes rutes no s'han pogut carregar. Actualitza per tornar-ho a provar.") }
        items(state.routes, key = { it.detail.id }) { route ->
            NearbyFeedRouteCard(route, isDark, onClick = { onOpen(route.detail) })
        }
    }
    }
}

@Composable
fun NearbyFeedRouteCard(route: NearbyFeedRoute, isDark: Boolean, onClick: () -> Unit = {}) {
    val detail = route.detail
    UserRouteCard(
        route = UserRouteItem(detail.id, detail.title, detail.distance, detail.elevation,
            detail.duration, detail.difficulty, detail.points,
            isPublic = detail.isPublic, isMine = detail.isMine),
        isDark = isDark,
        onClick = onClick,
        coverPhotoUrl = route.coverPhotoUrl,
    )
}

// Sample geometry exists only in preview data, never in the runtime feed.
private fun previewFeedRoute() = NearbyFeedRoute(
    RouteDetail("preview-feed", "Volta pel bosc de Bellver", "3,4 km", "+110 m", "45 min", "Moderada",
        "Volta pel bosc", listOf(LatLng(39.563, 2.619), LatLng(39.566, 2.622),
            LatLng(39.569, 2.618), LatLng(39.563, 2.619)), listOf(80f, 110f, 95f)),
    null,
)

@Composable
internal fun NearbyFeedPreviewContent(isDark: Boolean) {
    NearbyFeedContent(NearbyFeedState(routes = listOf(previewFeedRoute())), isDark)
}

@Preview(name = "Targeta de ruta · clar", showBackground = true)
@Composable
private fun NearbyRouteCardLightPreview() {
    RutetaTheme(darkTheme = false) { Surface { Box(Modifier.padding(20.dp)) { NearbyFeedRouteCard(previewFeedRoute(), false) } } }
}

@Preview(name = "Targeta de ruta · fosc", showBackground = true)
@Composable
private fun NearbyRouteCardDarkPreview() {
    RutetaTheme(darkTheme = true) { Surface { Box(Modifier.padding(20.dp)) { NearbyFeedRouteCard(previewFeedRoute(), true) } } }
}

@Preview(name = "Feed · buit", showBackground = true)
@Composable
private fun NearbyFeedEmptyPreview() {
    RutetaTheme { NearbyFeedContent(NearbyFeedState(), false) }
}

@Preview(name = "Feed · error", showBackground = true)
@Composable
private fun NearbyFeedErrorPreview() {
    RutetaTheme { NearbyFeedContent(NearbyFeedState(error = "No s'ha pogut obtenir la ubicació."), false) }
}
