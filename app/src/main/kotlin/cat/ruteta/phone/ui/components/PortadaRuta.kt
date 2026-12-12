package cat.ruteta.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cat.ruteta.phone.routes.LatLng

/**
 * Portada de una ruta, como en Wikiloc: primero el mapa con el trazado y, si se desliza hacia la
 * izquierda, la foto de portada (una de las fotos de sus waypoints).
 *
 * Si la ruta no tiene portada, solo se ve el mapa y no se puede deslizar.
 *
 * @param points trazado de la ruta; si tiene menos de dos puntos se muestra sinTrazado.
 * @param urlPortada foto de portada («/api/v1/photos/31»), o null si no hay.
 * @param sinTrazado lo que se dibuja cuando la ruta no tiene trazado.
 */
@Composable
fun PortadaRuta(
    points: List<LatLng>,
    routeColor: Color,
    urlPortada: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    sinTrazado: @Composable () -> Unit = {},
) {
    // Primera página: el mapa con el trazado.
    val mapa: @Composable () -> Unit = {
        if (points.size >= 2) {
            RouteMapSnippet(points = points, routeColor = routeColor, modifier = Modifier.fillMaxSize(), shape = shape)
        } else {
            sinTrazado()
        }
    }

    if (urlPortada == null) {
        Box(modifier) { mapa() }
        return
    }

    val pager = rememberPagerState(pageCount = { 2 })
    Box(modifier.clip(shape)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { pagina ->
            Box(Modifier.fillMaxSize()) {
                if (pagina == 0) {
                    mapa()
                    // Capa transparente por encima del mapa: el mapa es un WebView y se quedaría
                    // los toques. Así el deslizamiento llega al pager y el toque a la tarjeta.
                    Box(Modifier.fillMaxSize().pointerInput(Unit) {})
                } else {
                    FotoRuteta(
                        url = urlPortada,
                        contentDescription = "Foto de portada",
                        ladoMaximo = 1080,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        // Puntos que indican en qué página se está (mapa o foto).
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(2) { i ->
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (pager.currentPage == i) Color.White else Color.White.copy(alpha = 0.45f)),
                )
            }
        }
    }
}
