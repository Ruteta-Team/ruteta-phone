package cat.ruteta.phone.ui.screens

import androidx.compose.ui.res.stringResource
import cat.ruteta.phone.R

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RemoteRouteRepository
import cat.ruteta.phone.data.routing.RouteMetrics
import cat.ruteta.phone.data.routing.RouteNetworkClient
import cat.ruteta.phone.data.routing.RoutePreviewException
import cat.ruteta.phone.data.routing.RoutePreviewRequest
import cat.ruteta.phone.data.routing.RoutePreviewResponse
import cat.ruteta.phone.data.routing.RouteRepository
import cat.ruteta.phone.data.routing.RoutingProfile
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.LocationTrackingService
import cat.ruteta.phone.gps.TrackingStatus
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.routes.follow.RouteFollower
import cat.ruteta.phone.routes.toEntity
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.ui.viewmodel.RouteViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
    enableWaypointSelection: Boolean = true,
    showMarkedRoute: Boolean = false,
    // Seguir la ruta marcada mientras se graba: la línea se acorta al avanzar (RouteFollower).
    followMarkedRoute: Boolean = false,
    // Seguir al usuario con la cámara (grabando). Si arrastra el mapa se llama a onUserMovedMap
    // y quien llama decide cuándo volver a activarlo (botón de centrar).
    followUserLocation: Boolean = false,
    // Alto (dp) que tapa el panel inferior, para dejar al usuario en el centro de lo visible.
    followBottomInsetDp: Int = 0,
    onUserMovedMap: () -> Unit = {},
    // Usar un RouteViewModel con un repositorio simulado cuando estamos en vista previa de Compose (LocalInspectionMode)
    // para evitar la inicialización de RouteNetworkClient/OkHttpClient en el entorno Layoutlib del Preview.
    routeViewModel: RouteViewModel = if (LocalInspectionMode.current) {
        viewModel { RouteViewModel(repository = PreviewRouteRepository) }
    } else {
        val context = LocalContext.current
        viewModel {
            RouteViewModel(RemoteRouteRepository(RouteNetworkClient.create(SesionStore(context))))
        }
    },
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val currentEnableWaypointSelection by rememberUpdatedState(enableWaypointSelection)
    val trackingStatus by GpsTrackingManager.status.collectAsStateWithLifecycle()
    val lastLocation by GpsTrackingManager.lastLocation.collectAsStateWithLifecycle()
    val waypoints by routeViewModel.waypoints.collectAsStateWithLifecycle()
    val routeGeoJson by routeViewModel.routeGeoJson.collectAsStateWithLifecycle()
    val profile by routeViewModel.profile.collectAsStateWithLifecycle()
    val metrics by routeViewModel.metrics.collectAsStateWithLifecycle()
    val isLoading by routeViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by routeViewModel.errorMessage.collectAsStateWithLifecycle()
    val markedRoute by RouteSelectionManager.selected.collectAsStateWithLifecycle()
    val followState by RouteFollower.state.collectAsStateWithLifecycle()
    val isFollowing = followMarkedRoute && followState != null
    val inPreview = LocalInspectionMode.current

    val coroutineScope = rememberCoroutineScope()
    var isSavedLocally by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var customRouteTitle by remember { mutableStateOf("") }
    var publicRoute by remember { mutableStateOf(false) }

    LaunchedEffect(waypoints, profile) {
        isSavedLocally = false
    }

    val uploadClientId = remember(routeGeoJson) { java.util.UUID.randomUUID().toString() }
    val handleSaveRoute: (String) -> Unit = { titleParam ->
        val currentMetrics = metrics
        val currentGeoJson = routeGeoJson
        if (currentMetrics != null && !currentGeoJson.isNullOrBlank() && waypoints.size >= 2) {
            coroutineScope.launch {
                runCatching {
                    val routeId = uploadClientId
                    
                    // Extraer la geometría detallada completa del GeoJSON (no solo waypoints rectos)
                    val detailedPoints = runCatching {
                        val rootObj = com.google.gson.JsonParser.parseString(currentGeoJson).asJsonObject
                        val geomObj = rootObj.getAsJsonObject("geometry")
                        val coordsArr = geomObj.getAsJsonArray("coordinates")
                        coordsArr.map { el ->
                            val arr = el.asJsonArray
                            cat.ruteta.phone.routes.LatLng(arr[1].asDouble, arr[0].asDouble)
                        }
                    }.getOrElse {
                        waypoints.map { cat.ruteta.phone.routes.LatLng(it.latitude, it.longitude) }
                    }

                    val waypointsList = waypoints.map { cat.ruteta.phone.routes.LatLng(it.latitude, it.longitude) }
                    val distKm = currentMetrics.distanceMeters / 1000.0
                    val distStr = if (distKm >= 1.0) String.format(java.util.Locale.ROOT, "%.1f km", distKm) else "${currentMetrics.distanceMeters.toInt()} m"
                    
                    val elevProfile = runCatching {
                        val coordinates = com.google.gson.JsonParser.parseString(currentGeoJson).asJsonObject
                            .getAsJsonObject("geometry").getAsJsonArray("coordinates")
                        val values = coordinates.map { it.asJsonArray.toList().getOrNull(2)?.asFloat }
                        if (values.size >= 2 && values.all { it != null && it.isFinite() }) values.filterNotNull() else emptyList()
                    }.getOrDefault(emptyList())
                    val detail = cat.ruteta.phone.routes.RouteDetail(
                        id = routeId,
                        title = titleParam,
                        distance = distStr,
                        elevation = "+${currentMetrics.ascentMeters.toInt()} m",
                        duration = "${currentMetrics.estimatedDurationSeconds / 60} min",
                        difficulty = if (currentMetrics.ascentMeters > 300) "Difícil" else if (currentMetrics.ascentMeters > 100) "Moderada" else "Fácil",
                        description = "Ruta detallada trazada en el mapa con OpenRouteService.",
                        points = detailedPoints,
                        elevationProfile = elevProfile,
                        distanceMeters = currentMetrics.distanceMeters,
                        ascentMeters = currentMetrics.ascentMeters,
                        estimatedDurationSeconds = currentMetrics.estimatedDurationSeconds,
                    )

                    val repo = SavedRouteRepository.create(context)
                    val entity = detail.toEntity(profile = profile.apiValue).copy(
                        distanceMeters = currentMetrics.distanceMeters,
                        ascentMeters = currentMetrics.ascentMeters,
                        estimatedDurationSeconds = currentMetrics.estimatedDurationSeconds,
                        geoJsonGeometry = currentGeoJson,
                        waypointsJson = com.google.gson.Gson().toJson(waypointsList)
                    )
                    repo.uploadRoute(entity, isPublic = publicRoute)
                    
                    isSavedLocally = true
                    android.widget.Toast.makeText(context, "Ruta guardada al compte i disponible al telèfon.", android.widget.Toast.LENGTH_LONG).show()

                    // Limpiar la ruta en edición para dejar el mapa listo para un nuevo trazado
                    routeViewModel.clearRoute()
                }.onFailure { error ->
                    android.widget.Toast.makeText(context, "Error al guardar la ruta: ${error.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val triggerSave: () -> Unit = {
        customRouteTitle = "Ruta ${if (profile == RoutingProfile.FOOT_HIKING) "Senderismo" else "A pie"} (${waypoints.size} pts)"
        publicRoute = false
        showSaveDialog = true
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        hasLocationPermission = fineLocationGranted
        if (fineLocationGranted) {
            startTracking(context)
        }
    }

    // Al entrar en la pantalla Mapas: solicitar permisos o iniciar seguimiento GPS inmediatamente
    LaunchedEffect(Unit) {
        if (hasLocationPermission) {
            startTracking(context)
        } else {
            requestLocationPermissions(permissionLauncher)
        }
    }

    // Sincronizar el modo oscuro/claro con el WebView del mapa
    LaunchedEffect(isDark, isMapLoaded) {
        if (isMapLoaded) {
            webViewRef?.evaluateJavascript(
                "if (window.setDarkMode) { window.setDarkMode($isDark); }",
                null,
            )
        }
    }

    // Sincronizar si el mapa permite edición de waypoints (ej. desactivado en RecordScreen)
    LaunchedEffect(enableWaypointSelection, isMapLoaded) {
        if (isMapLoaded) {
            webViewRef?.evaluateJavascript(
                "if (window.setWaypointSelectionEnabled) { window.setWaypointSelectionEnabled($enableWaypointSelection); }",
                null,
            )
        }
    }

    // Dibujar (o quitar) la ruta marcada para realizar solo si showMarkedRoute es true
    LaunchedEffect(markedRoute, isMapLoaded, showMarkedRoute, isFollowing) {
        // Durante el seguimiento la dibuja el efecto de abajo (solo lo que falta).
        if (!isMapLoaded || !showMarkedRoute || isFollowing) return@LaunchedEffect
        val route = markedRoute
        if (route == null) {
            webViewRef?.evaluateJavascript("if (window.clearMarkedRoute) { window.clearMarkedRoute(); }", null)
        } else {
            val coords = route.points.joinToString(prefix = "[", postfix = "]", separator = ",") {
                "[${it.lat},${it.lng}]"
            }
            webViewRef?.evaluateJavascript(
                "if (window.showRoute) { window.showRoute($coords, '#7C3AED'); }",
                null,
            )
        }
    }

    // Seguimiento de la ruta marcada: arrancarlo y dibujar lo que falta y el camino hasta ella
    LaunchedEffect(followMarkedRoute) {
        if (followMarkedRoute && !inPreview) RouteFollower.attach(context)
    }

    LaunchedEffect(followState, isMapLoaded, followMarkedRoute) {
        if (!isMapLoaded || !followMarkedRoute) return@LaunchedEffect
        val state = followState
        if (state == null) {
            webViewRef?.evaluateJavascript("if (window.clearRouteFollow) { window.clearRouteFollow(); }", null)
        } else {
            val remaining = state.remaining.toJsLatLngs()
            val approach = state.approach.toJsLatLngs()
            webViewRef?.evaluateJavascript(
                "if (window.updateRouteFollow) { window.updateRouteFollow($remaining, $approach, '#7C3AED'); }",
                null,
            )
        }
    }

    // Seguimiento de la ubicación: se activa/desactiva en el JS (window.setFollowUser).
    val currentOnUserMovedMap by rememberUpdatedState(onUserMovedMap)
    LaunchedEffect(followUserLocation, followBottomInsetDp, isMapLoaded) {
        if (isMapLoaded) {
            webViewRef?.evaluateJavascript(
                "if (window.setFollowUser) { window.setFollowUser($followUserLocation, $followBottomInsetDp); }",
                null,
            )
        }
    }

    // Efecto reactivo: inyectar la ubicación al WebView en cuanto se recibe del GPS o el mapa termina de cargar
    LaunchedEffect(lastLocation, isMapLoaded) {
        lastLocation?.let { loc ->
            webViewRef?.evaluateJavascript(
                "if (window.updateUserLocation) { window.updateUserLocation(${loc.latitude}, ${loc.longitude}, ${loc.accuracy}, false, ${loc.bearingOrNull()}); }",
                null,
            )
        }
    }

    // --- INTEGRACIÓN REACTIVA (Semana 3): Waypoints y Geometría desde el RouteViewModel ---
    val waypointsJson = remember(waypoints) {
        waypoints.joinToString(prefix = "[", postfix = "]") { "[${it.longitude}, ${it.latitude}]" }
    }

    LaunchedEffect(waypointsJson, isMapLoaded) {
        if (isMapLoaded) {
            webViewRef?.evaluateJavascript(
                "if (window.setWaypoints) { window.setWaypoints($waypointsJson); }",
                null,
            )
        }
    }

    LaunchedEffect(routeGeoJson, isMapLoaded) {
        if (isMapLoaded) {
            val payload = routeGeoJson ?: "null"
            webViewRef?.evaluateJavascript(
                "if (window.setRouteGeometry) { window.setRouteGeometry($payload); }",
                null,
            )
        }
    }

    val isInspectionMode = LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 1. MAPA WEBVIEW (Leaflet + OpenStreetMap)
        if (isInspectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xFF101213) else Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "🗺️ Vista previa del mapa",
                    color = if (isDark) Color.White else Color.DarkGray,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = true
                        settings.allowContentAccess = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)

                        // Modo de caché óptimo: usa caché local cuando no hay conexión
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                Log.d("RutetaMap", "JS Console [${consoleMessage?.messageLevel()}]: ${consoleMessage?.message()} (line ${consoleMessage?.lineNumber()})")
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                Log.d("RutetaMap", "WebView onPageFinished: $url")
                                isMapLoaded = true
                                evaluateJavascript(
                                    "if (window.setDarkMode) { window.setDarkMode($isDark); }",
                                    null,
                                )
                                evaluateJavascript(
                                    "if (window.setWaypointSelectionEnabled) { window.setWaypointSelectionEnabled($currentEnableWaypointSelection); }",
                                    null,
                                )
                                evaluateJavascript(
                                    "if (window.invalidateMapSize) { window.invalidateMapSize(); }",
                                    null,
                                )
                                lastLocation?.let { loc ->
                                    evaluateJavascript(
                                        "if (window.updateUserLocation) { window.updateUserLocation(${loc.latitude}, ${loc.longitude}, ${loc.accuracy}, true, ${loc.bearingOrNull()}); }",
                                        null,
                                    )
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                super.onReceivedError(view, request, error)
                                Log.e("RutetaMap", "WebView Error: ${error?.description} for URL: ${request?.url}")
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?,
                            ) {
                                super.onReceivedHttpError(view, request, errorResponse)
                                Log.e("RutetaMap", "WebView HTTP Error: ${errorResponse?.statusCode} for URL: ${request?.url}")
                            }
                        }

                        loadUrl("file:///android_asset/site/index.html")
                        addJavascriptInterface(
                            MapJavaScriptBridge(
                                onMapClicked = { lat, lng ->
                                    if (currentEnableWaypointSelection) {
                                        routeViewModel.addWaypoint(lat, lng)
                                        Log.d("RutetaMap", "Waypoint added via map click: lat=$lat, lng=$lng")
                                    }
                                },
                                onWaypointMoved = { index, lat, lng ->
                                    if (currentEnableWaypointSelection) {
                                        routeViewModel.updateWaypoint(index, lat, lng)
                                        Log.d("RutetaMap", "Waypoint $index moved: lat=$lat, lng=$lng")
                                    }
                                },
                                onWaypointRemoved = { index ->
                                    if (currentEnableWaypointSelection) {
                                        routeViewModel.removeWaypoint(index)
                                        Log.d("RutetaMap", "Waypoint $index removed via popup")
                                    }
                                },
                                onUserMovedMap = { currentOnUserMovedMap() },
                            ),
                            "AndroidBridge"
                        )
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. CABECERA SUPERIOR FLOTANTE + CHIPS DE PLANIFICACIÓN (Opcional)
        if (showTopBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                    .align(Alignment.TopCenter),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "mapa.",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.SansSerif,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when (trackingStatus) {
                                    TrackingStatus.Tracking -> "● Ubicació en temps real."
                                    TrackingStatus.Paused -> "⏸ Seguiment en pausa."
                                    is TrackingStatus.Error -> "⚠️ ${(trackingStatus as TrackingStatus.Error).message}"
                                    TrackingStatus.Idle -> "Cercant senyal GPS..."
                                },
                                fontSize = 12.sp,
                                color = when (trackingStatus) {
                                    TrackingStatus.Tracking -> Color(0xFF10B981)
                                    TrackingStatus.Paused -> Color(0xFFF59E0B)
                                    is TrackingStatus.Error -> MaterialTheme.colorScheme.error
                                    TrackingStatus.Idle -> MaterialTheme.colorScheme.primary
                                },
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        // Indicador de coordenadas en tiempo real
                        lastLocation?.let { loc ->
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "%.4f, %.4f".format(loc.latitude, loc.longitude),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "±%.1fm • %.0fm alt".format(loc.accuracy, loc.altitude),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }

                if (enableWaypointSelection) {
                    Spacer(modifier = Modifier.height(8.dp))
                    RouteOptionsChipRow(
                        profile = profile,
                        onProfileSelected = routeViewModel::setProfile,
                    )
                }
            }
        }

        // 3. BOTÓN FLOTANTE "MI UBICACIÓN" + PANEL DE PLANIFICACIÓN DE RUTA
        val showPlanningCard = enableWaypointSelection &&
            (waypoints.isNotEmpty() || isLoading || errorMessage != null)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.End,
        ) {
            FloatingActionButton(
                onClick = {
                    if (hasLocationPermission) {
                        if (trackingStatus !is TrackingStatus.Tracking) {
                            startTracking(context)
                        }
                        webViewRef?.evaluateJavascript(
                            "if (window.centerOnUser) { window.centerOnUser(); }",
                            null,
                        )
                    } else {
                        requestLocationPermissions(permissionLauncher)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "Ir a mi ubicación",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }

            if (showPlanningCard) {
                Spacer(modifier = Modifier.height(10.dp))
                RoutePlanningCard(
                    waypointCount = waypoints.size,
                    metrics = metrics,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onUndoWaypoint = routeViewModel::removeLastWaypoint,
                    onClearRoute = routeViewModel::clearRoute,
                    onRetry = routeViewModel::requestRoutePreview,
                    onDismissError = routeViewModel::clearError,
                    onSaveRoute = triggerSave,
                    isSaved = isSavedLocally,
                )
            }
        }

        if (showSaveDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showSaveDialog = false },
                title = { Text("Guardar ruta al telèfon") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Ruta pública", modifier = Modifier.weight(1f))
                            androidx.compose.material3.Switch(checked = publicRoute, onCheckedChange = { publicRoute = it })
                        }
                        Text("Introdueix un nom per identificar la ruta:")
                        androidx.compose.material3.OutlinedTextField(
                            value = customRouteTitle,
                            onValueChange = { customRouteTitle = it },
                            singleLine = true,
                            label = { Text("Nom de la ruta") }
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showSaveDialog = false
                            handleSaveRoute(customRouteTitle.ifBlank { "Ruta sense títol" })
                        }
                    ) {
                        Text("Guardar")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showSaveDialog = false }) {
                        Text("Enrere")
                    }
                }
            )
        }
    }
}

@Composable
private fun RouteOptionsChipRow(
    profile: RoutingProfile,
    onProfileSelected: (RoutingProfile) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val chipColors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        )

        FilterChip(
            selected = profile == RoutingProfile.FOOT_WALKING,
            onClick = { onProfileSelected(RoutingProfile.FOOT_WALKING) },
            label = { Text(RoutingProfile.FOOT_WALKING.label, fontSize = 12.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            colors = chipColors,
            shape = RoundedCornerShape(50),
        )

        FilterChip(
            selected = profile == RoutingProfile.FOOT_HIKING,
            onClick = { onProfileSelected(RoutingProfile.FOOT_HIKING) },
            label = { Text(RoutingProfile.FOOT_HIKING.label, fontSize = 12.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Hiking,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            colors = chipColors,
            shape = RoundedCornerShape(50),
        )
    }
}

@Composable
private fun RoutePlanningCard(
    waypointCount: Int,
    metrics: RouteMetrics?,
    isLoading: Boolean,
    errorMessage: String?,
    onUndoWaypoint: () -> Unit,
    onClearRoute: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onSaveRoute: () -> Unit,
    isSaved: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (waypointCount >= 2) {
                            TextButton(onClick = onRetry) {
                                Text("Reintentar", fontSize = 12.sp)
                            }
                        }
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar aviso",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Generant ruta...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else if (metrics != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RouteMetricItem(
                        label = stringResource(R.string.metric_distance),
                        value = formatDistance(metrics.distanceMeters),
                    )
                    RouteMetricItem(
                        label = "Desnivell +",
                        value = "${metrics.ascentMeters.toInt()} m",
                    )
                    RouteMetricItem(
                        label = "Temps estimat",
                        value = formatDuration(metrics.estimatedDurationSeconds),
                    )
                }
            } else if (waypointCount == 1 && errorMessage == null) {
                Text(
                    text = "Afegeix punts a la ruta polsant damunt el mapa.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$waypointCount ${if (waypointCount == 1) "punt" else "punts"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (metrics != null) {
                        OutlinedButton(
                            onClick = onSaveRoute,
                            enabled = !isSaved,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(if (isSaved) "Guardada" else "Guardar", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    OutlinedButton(
                        onClick = onUndoWaypoint,
                        enabled = waypointCount > 0,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Desfer", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = onClearRoute,
                        enabled = waypointCount > 0,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Tornar a començar", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }

                    IconButton(
                        onClick = onRetry,
                        enabled = waypointCount >= 2 && !isLoading,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Recalcular ruta",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteMetricItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun formatDistance(meters: Double): String =
    if (meters >= 1000.0) {
        "%.2f km".format(meters / 1000.0)
    } else {
        "%.0f m".format(meters)
    }

private fun formatDuration(seconds: Long): String {
    val totalMinutes = (seconds / 60L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0) "${hours}h ${minutes}m" else "$minutes min"
}

/**
 * Dirección de avance para la flecha del marcador, como texto JS: grados desde el norte o `null`.
 * El GPS solo la da cuando el usuario se mueve; parado, el mapa la calcula con el desplazamiento.
 */
private fun android.location.Location.bearingOrNull(): String =
    if (hasBearing() && hasSpeed() && speed >= 0.5f) bearing.toString() else "null"

/** Lista de puntos como array JS de [lat, lng] para Leaflet. */
private fun List<cat.ruteta.phone.routes.LatLng>.toJsLatLngs(): String =
    joinToString(prefix = "[", postfix = "]", separator = ",") { "[${it.lat},${it.lng}]" }

private fun requestLocationPermissions(
    launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
) {
    val permissions = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    launcher.launch(permissions.toTypedArray())
}

@SuppressLint("MissingPermission")
private fun startTracking(context: Context) {
    try {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        fusedClient.lastLocation.addOnSuccessListener { loc ->
            loc?.let {
                CoroutineScope(Dispatchers.Default).launch {
                    GpsTrackingManager.emitLocation(it)
                }
            }
        }
    } catch (_: SecurityException) {
    }

    context.startService(
        Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_START
        }
    )
}

// Repositorio de rutas simulado utilizado durante la inspección en vista previa de Compose
private object PreviewRouteRepository : RouteRepository {
    override suspend fun previewRoute(request: RoutePreviewRequest): Result<RoutePreviewResponse> {
        return Result.failure(RoutePreviewException("Preview mode"))
    }
}

@Preview(showBackground = true)
@Composable
fun MapScreenPreview() {
    RutetaTheme {
        MapScreen()
    }
}

class MapJavaScriptBridge(
    private val onMapClicked: (Double, Double) -> Unit,
    private val onWaypointMoved: (Int, Double, Double) -> Unit,
    private val onWaypointRemoved: (Int) -> Unit,
    // El usuario ha arrastrado el mapa con el dedo (deja de seguir su ubicación).
    private val onUserMovedMap: () -> Unit = {},
) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun onMapClicked(lat: Double, lng: Double) {
        mainHandler.post {
            onMapClicked.invoke(lat, lng)
        }
    }

    @JavascriptInterface
    fun onWaypointMoved(index: Int, lat: Double, lng: Double) {
        mainHandler.post {
            onWaypointMoved.invoke(index, lat, lng)
        }
    }

    @JavascriptInterface
    fun onWaypointRemoved(index: Int) {
        mainHandler.post {
            onWaypointRemoved.invoke(index)
        }
    }

    @JavascriptInterface
    fun onUserMovedMap() {
        mainHandler.post {
            onUserMovedMap.invoke()
        }
    }
}
