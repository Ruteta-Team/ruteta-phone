package cat.ruteta.phone.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.LocationTrackingService
import cat.ruteta.phone.gps.TrackingStatus
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.ui.theme.RutetaTheme
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    showTopBar: Boolean = true,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val trackingStatus by GpsTrackingManager.status.collectAsStateWithLifecycle()
    val lastLocation by GpsTrackingManager.lastLocation.collectAsStateWithLifecycle()
    val markedRoute by RouteSelectionManager.selected.collectAsStateWithLifecycle()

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

    // Dibujar (o quitar) la ruta marcada para realizar
    LaunchedEffect(markedRoute, isMapLoaded) {
        if (!isMapLoaded) return@LaunchedEffect
        val route = markedRoute
        if (route == null) {
            webViewRef?.evaluateJavascript("if (window.clearRoute) { window.clearRoute(); }", null)
        } else {
            val coords = route.points.joinToString(prefix = "[", postfix = "]", separator = ",") {
                "[${it.lng},${it.lat}]"
            }
            webViewRef?.evaluateJavascript(
                "if (window.showRoute) { window.showRoute($coords, '#7C3AED'); }",
                null,
            )
        }
    }

    // Efecto reactivo: inyectar la ubicación al WebView en cuanto se recibe del GPS o el mapa termina de cargar
    LaunchedEffect(lastLocation, isMapLoaded) {
        lastLocation?.let { loc ->
            webViewRef?.evaluateJavascript(
                "if (window.updateUserLocation) { window.updateUserLocation(${loc.latitude}, ${loc.longitude}, ${loc.accuracy}, false); }",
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
        // 1. MAPA WEBVIEW (MapLibre + OpenStreetMap)
        if (isInspectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isDark) Color(0xFF101213) else Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "🗺️ Vista previa de Mapa (MapLibre OSM)",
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

                        // Modo de caché óptimo: usa caché local cuando no hay conexión
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isMapLoaded = true
                                evaluateJavascript(
                                    "if (window.setDarkMode) { window.setDarkMode($isDark); }",
                                    null,
                                )
                                lastLocation?.let { loc ->
                                    evaluateJavascript(
                                        "if (window.updateUserLocation) { window.updateUserLocation(${loc.latitude}, ${loc.longitude}, ${loc.accuracy}, true); }",
                                        null,
                                    )
                                }
                            }
                        }

                        loadUrl("file:///android_asset/site/index.html")
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. CABECERA SUPERIOR FLOTANTE (Opcional)
        if (showTopBar) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                    .align(Alignment.TopCenter),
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
                            text = "Mapa de Rutas",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when (trackingStatus) {
                                TrackingStatus.Tracking -> "● Ubicación en tiempo real"
                                TrackingStatus.Paused -> "⏸ Seguimiento pausado"
                                is TrackingStatus.Error -> "⚠️ ${(trackingStatus as TrackingStatus.Error).message}"
                                TrackingStatus.Idle -> "Conectando GPS..."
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
        }

        // 2b. TARJETA DE LA RUTA MARCADA (solo en la pestaña Mapas)
        val route = markedRoute
        if (showTopBar && route != null) {
            MarkedRouteCard(
                route = route,
                onClear = RouteSelectionManager::clear,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, end = 96.dp, bottom = 28.dp),
            )
        }

        // 3. ÚNICO BOTÓN FLOTANTE "MI UBICACIÓN" (Abajo a la derecha)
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
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 28.dp, end = 20.dp),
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
    }
}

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

@Preview(showBackground = true)
@Composable
fun MapScreenPreview() {
    RutetaTheme {
        MapScreen()
    }
}
