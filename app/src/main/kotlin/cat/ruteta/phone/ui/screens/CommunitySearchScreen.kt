package cat.ruteta.phone.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cat.ruteta.phone.ui.viewmodel.CommunityViewModel
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.tooling.preview.Preview
import android.content.res.Configuration
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.ui.viewmodel.CommunityState
import cat.ruteta.phone.ui.viewmodel.CommunityRoute
import cat.ruteta.phone.ui.viewmodel.CommunityAuthor
import cat.ruteta.phone.data.places.Place

@Preview(name = "Comunitat · Palma", showBackground = true)
@Preview(name = "Comunitat · Palma · fosc", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CommunitySearchPreview() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    RutetaTheme(darkTheme = dark) {
        Surface {
            CommunitySearchContent(
                isDark = dark,
                state = CommunityState(
                    place = Place("municipality-07040", "Palma", "municipality-07040",
                        "MUNICIPALITY", 39.57, 2.65, emptyList(), 10.0),
                    placeQuery = "Palma",
                    loading = false,
                    routes = listOf(
                        CommunityRoute(31, "Volta pel bosc de Bellver", "MODERADA",
                            3400.0, 110.0, 2700, 1240.0, CommunityAuthor(7, "joana.ferrer"), false),
                        CommunityRoute(32, "Passeig per la badia", "FACIL",
                            6200.0, 25.0, 5400, 2800.0, CommunityAuthor(8, "xesc"), false),
                    ),
                ),
            )
        }
    }
}

@Composable
fun CommunitySearchScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean,
    onNavigateToRecord: () -> Unit,
    model: CommunityViewModel = viewModel(),
) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var locationMessage by remember { mutableStateOf<String?>(null) }
    val locate: () -> Unit = {
        scope.launch {
            try {
                val location = kotlinx.coroutines.withTimeoutOrNull(15000) {
                    com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            com.google.android.gms.tasks.CancellationTokenSource().token).await()
                }
                if (location != null) model.useLocation(location.latitude, location.longitude)
                else locationMessage = "No s'ha pogut obtenir la ubicació. Pots cercar un lloc."
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { locationMessage = "No s'ha pogut obtenir la ubicació." }
        }
    }
    fun hasLocation() = androidx.core.content.ContextCompat.checkSelfPermission(context,
        android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
        androidx.core.content.ContextCompat.checkSelfPermission(context,
            android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (hasLocation()) locate() else locationMessage = "Pots cercar un lloc sense donar permís d'ubicació."
    }
    LaunchedEffect(Unit) { if (hasLocation() && state.place == null) locate() }
    locationMessage?.let { message ->
        AlertDialog(onDismissRequest = { locationMessage = null }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { locationMessage = null }) { Text("D'acord") } })
    }
    CommunitySearchContent(
        state, modifier, isDark, onNavigateToRecord,
        model::placeQuery, model::loadCatalog, model::select, model::radius,
        model::keywords, { model.search() }, model::open, model::closeDetail,
        onNearMe = {
            if (hasLocation()) locate()
            else permission.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
        },
        onSort = model::sort, onFilters = model::filters, onClearPlace = model::clearPlace,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun CommunitySearchContent(
    state: cat.ruteta.phone.ui.viewmodel.CommunityState,
    modifier: Modifier = Modifier,
    isDark: Boolean,
    onNavigateToRecord: () -> Unit = {},
    onPlaceQuery: (String) -> Unit = {},
    onLoadCatalog: () -> Unit = {},
    onSelect: (cat.ruteta.phone.data.places.Place) -> Unit = {},
    onRadius: (Int) -> Unit = {},
    onKeywords: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    onOpen: (Long) -> Unit = {},
    onCloseDetail: () -> Unit = {},
    onNearMe: () -> Unit = {},
    onSort: (String) -> Unit = {},
    onFilters: (Map<String, String>) -> Unit = {},
    onClearPlace: () -> Unit = {},
) {
    val suggestions = remember(state.catalog, state.placeQuery, state.place) {
        state.catalog?.search(state.placeQuery).orEmpty()
    }
    Box(modifier.fillMaxSize()) {
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = { if (!state.loading) onSearch() },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text("comunitat.", fontSize = androidx.compose.ui.unit.TextUnit(32f, androidx.compose.ui.unit.TextUnitType.Sp),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground)
            }
            item {
                SearchBarInput(query = state.placeQuery, onQueryChange = onPlaceQuery, isDark = isDark)
            }
            if (state.catalogError) item {
                Text("No s'ha pogut carregar el catàleg de llocs.")
                TextButton(onClick = onLoadCatalog) { Text("Tornar-ho a provar") }
            }
            items(suggestions, key = { "place-" + it.id }) { place ->
                val municipality = state.catalog?.places?.firstOrNull { it.id == place.municipalityId }?.name.orEmpty()
                ListItem(
                    headlineContent = { Text(place.name) },
                    supportingContent = { Text(if (place.type == "MUNICIPALITY") "Municipi" else "Nucli · $municipality") },
                    modifier = Modifier.clickable { onSelect(place) },
                )
            }
            state.place?.let { place ->
                item {
                    InputChip(selected = true, onClick = onClearPlace,
                        label = { Text("A prop de ${place.name} · Treure filtre") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 25, 50).forEach { radius ->
                            FilterChip(
                                selected = state.radiusKm == radius,
                                onClick = { onRadius(radius) },
                                label = { Text("$radius km") },
                            )
                        }
                    }
                }
            }
            item {
                Row {
                    if (state.place == null) Text("Més recents", modifier = Modifier.padding(12.dp))
                }
            }
            if (state.loading || state.detailLoading) item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            state.error?.let { error -> item {
                Text(error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onSearch() }) { Text("Tornar-ho a provar") }
            } }
            if (!state.loading && state.error == null && state.routes.isEmpty()) item {
                Text(if (state.place != null) "No hi ha rutes públiques en aquesta zona. Pots ampliar el radi." else "No s'han trobat rutes públiques.")
            }
            items(state.routes, key = { "route-" + it.id }) { route ->
                CommunityProfileRouteCard(route = route, isDark = isDark, onClick = { onOpen(route.id) })
            }
            if (state.routes.size == 50) item { Text("Es mostren fins a 50 rutes. Afina la cerca per veure altres resultats.") }
        }
        }
        state.detail?.let { detail ->
            RouteDetailScreen(
                route = detail, onBack = onCloseDetail, isDark = isDark,
                onNavigateToRecord = { onCloseDetail(); onNavigateToRecord() },
            )
        }
    }
}
