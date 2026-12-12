package cat.ruteta.phone.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import cat.ruteta.phone.routes.LatLng

/**
 * Muestra el trazado real de la ruta sobre un mapa real con calles (teselas de OpenStreetMap,
 * no interactivo). Se usa en las tarjetas de ruta del perfil y en la cabecera del detalle.
 *
 * Antes era un WebView con Leaflet superpuesto a RouteSketch, pero dentro de las tarjetas a
 * menudo no llegaba a pintar el mapa y se quedaba los toques. Ahora el mapa lo dibuja
 * MapaEstatico directamente con Compose (ver ese fichero).
 *
 * Con menos de dos puntos no hay ruta que encuadrar y se muestra solo RouteSketch.
 */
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
    MapaEstatico(points = points, routeColor = routeColor, modifier = modifier, shape = shape)
}
