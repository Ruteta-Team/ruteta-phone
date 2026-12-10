package cat.ruteta.phone.ui.components

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cat.ruteta.phone.routes.LatLng
import com.google.gson.Gson

private const val TAG = "RouteMapSnippet"

/**
 * Muestra el trazado real de la ruta sobre un mapa real con calles (OpenStreetMap no interactivo),
 * con RouteSketch como fondo instantáneo inmediato y WebView con Leaflet superpuesto transparente.
 *
 * Leaflet calcula el tamaño del mapa al crearlo. La WebView puede medir todavía 0 en ese momento
 * y entonces no carga ninguna tesela ni dibuja el trazado: solo se veía el RouteSketch de debajo.
 * Por eso se recalcula el tamaño y se encuadra la ruta al terminar de cargar y cada vez que la
 * vista cambia de tamaño. Los fallos se ven en el Logcat con la etiqueta `RouteMapSnippet`.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RouteMapSnippet(
    points: List<LatLng>,
    routeColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    if (points.size < 2) {
        RouteSketch(points = points, routeColor = routeColor, modifier = modifier, shape = shape)
        return
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF1B1E2B)),
    ) {
        // 1. Fondo inmediato con RouteSketch (respaldo visual instantáneo / offline)
        RouteSketch(points = points, routeColor = routeColor, modifier = Modifier.fillMaxSize(), shape = shape)

        // 2. WebView superpuesto con el mapa real de calles (Leaflet + OSM)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setOnTouchListener { view, _ ->
                        view.performClick()
                        true
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                            message?.let { Log.d(TAG, "JS: ${it.message()}") }
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            // Ya con la vista medida: recalcular tamaño y encuadrar la ruta.
                            view?.evaluateJavascript("if (window.fitRoute) { window.fitRoute(); }", null)
                            view?.postDelayed({
                                view.evaluateJavascript("if (window.fitRoute) { window.fitRoute(); }", null)
                            }, 300)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            super.onReceivedError(view, request, error)
                            Log.w(TAG, "Error cargando ${request?.url}: ${error?.description}")
                        }
                    }

                    val hexColor = String.format("#%06X", 0xFFFFFF and routeColor.toArgb())
                    val coordsJson = Gson().toJson(points.map { listOf(it.lng, it.lat) })

                    val html = """
                        <!DOCTYPE html>
                        <html>
                        <head>
                            <meta charset="utf-8" />
                            <meta name="viewport" content="width=device-width, initial-scale=1.0">
                            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                            <style>
                                html, body, #map { width: 100%; height: 100%; margin: 0; padding: 0; background: transparent; pointer-events: none; }
                                .leaflet-control-container { display: none !important; }
                            </style>
                        </head>
                        <body>
                            <div id="map"></div>
                            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                            <script>
                                try {
                                    if (typeof L === 'undefined') throw new Error('Leaflet no se ha cargado (sin red o CDN caído)');

                                    var map = L.map('map', {
                                        zoomControl: false,
                                        dragging: false,
                                        touchZoom: false,
                                        scrollWheelZoom: false,
                                        doubleClickZoom: false,
                                        boxZoom: false,
                                        keyboard: false
                                    }).setView([39.5696, 2.6502], 13);

                                    var tiles = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                                        maxZoom: 19,
                                        errorTileUrl: 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII='
                                    }).addTo(map);
                                    tiles.on('tileerror', function(e) {
                                        console.log('No se ha podido cargar la tesela ' + (e.tile && e.tile.src));
                                    });

                                    var coords = $coordsJson;
                                    var latLngs = coords.map(function(c) { return [c[1], c[0]]; });
                                    var polyline = L.polyline(latLngs, {
                                        color: '$hexColor',
                                        weight: 4,
                                        opacity: 0.9
                                    }).addTo(map);

                                    // Recalcula el tamaño (la vista puede medir 0 al crear el mapa) y encuadra la ruta.
                                    window.fitRoute = function() {
                                        map.invalidateSize();
                                        var size = map.getSize();
                                        if (size.x > 0 && size.y > 0) {
                                            map.fitBounds(polyline.getBounds(), { padding: [20, 20], maxZoom: 16 });
                                        }
                                    };
                                    window.addEventListener('resize', window.fitRoute);
                                    window.fitRoute();
                                } catch (e) {
                                    // El fondo RouteSketch sigue visible; el motivo queda en el Logcat.
                                    console.log('Mapa de la ruta no disponible: ' + e.message);
                                }
                            </script>
                        </body>
                        </html>
                    """.trimIndent()

                    loadDataWithBaseURL("https://app.ruteta.cat", html, "text/html", "UTF-8", null)
                }
            },
            update = { _ -> },
        )
    }
}
