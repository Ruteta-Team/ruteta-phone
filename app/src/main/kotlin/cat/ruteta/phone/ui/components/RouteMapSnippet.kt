package cat.ruteta.phone.ui.components

import android.annotation.SuppressLint
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cat.ruteta.phone.routes.LatLng
import com.google.gson.Gson

/**
 * Muestra el trazado real de la ruta sobre un mapa real con calles (OpenStreetMap no interactivo),
 * con RouteSketch como fondo instantáneo inmediato y WebView con Leaflet superpuesto transparente.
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
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            Log.d(
                                "RouteMapSnippet",
                                "JS Console [${consoleMessage?.messageLevel()}]: ${consoleMessage?.message()} (line ${consoleMessage?.lineNumber()})"
                            )
                            return true
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            Log.d("RouteMapSnippet", "onPageFinished: $url")
                            evaluateJavascript(
                                "if (window.invalidateSnippetMap) { window.invalidateSnippetMap(); }",
                                null
                            )
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            Log.e("RouteMapSnippet", "WebView Error: ${error?.description} for URL: ${request?.url}")
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            super.onReceivedHttpError(view, request, errorResponse)
                            Log.e("RouteMapSnippet", "WebView HTTP Error: ${errorResponse?.statusCode} for URL: ${request?.url}")
                        }
                    }

                    val hexColor = String.format("#%06X", (0xFFFFFF and routeColor.hashCode()))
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
                                var map = null;
                                var polyline = null;

                                window.invalidateSnippetMap = function() {
                                    if (map) {
                                        map.invalidateSize();
                                        if (polyline) {
                                            map.fitBounds(polyline.getBounds(), { padding: [20, 20], maxZoom: 16 });
                                        }
                                    }
                                };

                                try {
                                    map = L.map('map', {
                                        zoomControl: false,
                                        dragging: false,
                                        touchZoom: false,
                                        scrollWheelZoom: false,
                                        doubleClickZoom: false,
                                        boxZoom: false,
                                        keyboard: false
                                    }).setView([39.5696, 2.6502], 13);

                                    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                                        maxZoom: 19,
                                        errorTileUrl: 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII='
                                    }).addTo(map);

                                    var coords = $coordsJson;
                                    var latLngs = coords.map(function(c) { return [c[1], c[0]]; });
                                    polyline = L.polyline(latLngs, {
                                        color: '$hexColor',
                                        weight: 4,
                                        opacity: 0.9
                                    }).addTo(map);

                                    map.fitBounds(polyline.getBounds(), { padding: [20, 20], maxZoom: 16 });

                                    setTimeout(function() {
                                        window.invalidateSnippetMap();
                                    }, 200);
                                } catch (e) {
                                    console.error("Leaflet init error: " + e);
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
