package cat.ruteta.phone.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.routes.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

/**
 * Mapa estático con calles (teselas de OpenStreetMap, como un Google Maps sin mover) y la ruta
 * dibujada encima. Se usa en las portadas y cabeceras de las rutas.
 *
 * Se dibuja con Compose, sin WebView: el WebView de Leaflet que había antes a veces no llegaba a
 * pintar el mapa dentro de las tarjetas, y además se quedaba los toques y no dejaba deslizar la
 * portada. Aquí:
 *  1. se calcula el zoom con el que toda la ruta cabe en el recuadro, con un margen;
 *  2. se descargan solo las teselas de 256 px que caen dentro (con caché en memoria y en disco);
 *  3. se pintan las teselas y, encima, la ruta, con un punto en el inicio y otro en el final.
 * Mientras cargan las teselas (o si no hay conexión) se ve RouteSketch de fondo.
 *
 * Atribución obligatoria de OpenStreetMap en la esquina inferior derecha.
 */
@Composable
fun MapaEstatico(
    points: List<LatLng>,
    routeColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape,
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier = modifier.clip(shape).background(Color(0xFFE5E3DF))) {
        val densidad = LocalDensity.current
        val anchoPx = with(densidad) { maxWidth.toPx() }.toInt()
        val altoPx = with(densidad) { maxHeight.toPx() }.toInt()
        val margenPx = with(densidad) { 20.dp.toPx() }

        // Fondo mientras se cargan las teselas o si no hay conexión.
        RouteSketch(points = points, routeColor = routeColor, modifier = Modifier.fillMaxSize(), shape = shape)

        if (anchoPx <= 0 || altoPx <= 0 || points.size < 2) return@BoxWithConstraints

        // Encuadre: zoom y esquina superior izquierda, en píxeles «del mundo» a ese zoom.
        val encuadre = remember(points, anchoPx, altoPx) { calcularEncuadre(points, anchoPx, altoPx, margenPx) }
        // Teselas ya descargadas para este encuadre: clave «x/y» → imagen.
        val teselas = remember(encuadre) { mutableStateMapOf<String, ImageBitmap>() }

        LaunchedEffect(encuadre) {
            cargarTeselas(context, encuadre, anchoPx, altoPx) { clave, imagen -> teselas[clave] = imagen }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Teselas: cada una en su posición respecto a la esquina del encuadre.
            teselas.forEach { (clave, imagen) ->
                val (tx, ty) = clave.split('/').map { it.toInt() }
                drawImage(
                    image = imagen,
                    dstOffset = IntOffset(
                        (tx * TAM_TESELA - encuadre.origenX).toInt(),
                        (ty * TAM_TESELA - encuadre.origenY).toInt(),
                    ),
                    dstSize = IntSize(TAM_TESELA, TAM_TESELA),
                )
            }

            // La ruta, con un borde blanco para que se lea sobre cualquier fondo.
            val camino = Path()
            points.forEachIndexed { i, p ->
                val o = encuadre.aPantalla(p)
                if (i == 0) camino.moveTo(o.x, o.y) else camino.lineTo(o.x, o.y)
            }
            drawPath(camino, Color.White, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(camino, routeColor, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            // Inicio (verde) y final (rojo).
            drawCircle(Color.White, radius = 6.dp.toPx(), center = encuadre.aPantalla(points.first()))
            drawCircle(Color(0xFF16A34A), radius = 4.dp.toPx(), center = encuadre.aPantalla(points.first()))
            drawCircle(Color.White, radius = 6.dp.toPx(), center = encuadre.aPantalla(points.last()))
            drawCircle(Color(0xFFDC2626), radius = 4.dp.toPx(), center = encuadre.aPantalla(points.last()))
        }

        Text(
            text = "© OpenStreetMap",
            fontSize = 8.sp,
            color = Color(0xFF333333),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Color.White.copy(alpha = 0.7f))
                .padding(horizontal = 3.dp),
        )
    }
}

/** Tamaño de una tesela de OpenStreetMap, en píxeles. */
private const val TAM_TESELA = 256

/** Zoom máximo, para que una ruta muy corta no se vea a nivel de portal. */
private const val ZOOM_MAXIMO = 17

/**
 * Zoom elegido y posición del recuadro en el mapa del mundo (proyección Web Mercator, la de
 * OpenStreetMap y Google Maps), en píxeles a ese zoom.
 */
private data class Encuadre(val zoom: Int, val origenX: Double, val origenY: Double) {
    /** Posición en pantalla (píxeles dentro del recuadro) de un punto de la ruta. */
    fun aPantalla(p: LatLng): Offset =
        Offset((mundoX(p.lng, zoom) - origenX).toFloat(), (mundoY(p.lat, zoom) - origenY).toFloat())
}

/** Longitud → píxel X del mundo a un zoom. */
private fun mundoX(lng: Double, zoom: Int): Double = (lng + 180.0) / 360.0 * TAM_TESELA * (1 shl zoom)

/** Latitud → píxel Y del mundo a un zoom (Web Mercator). */
private fun mundoY(lat: Double, zoom: Int): Double {
    val rad = lat * PI / 180.0
    return (1.0 - ln(tan(rad) + 1.0 / kotlin.math.cos(rad)) / PI) / 2.0 * TAM_TESELA * (1 shl zoom)
}

/** Busca el zoom más grande con el que toda la ruta cabe en ancho × alto, dejando un margen. */
private fun calcularEncuadre(points: List<LatLng>, ancho: Int, alto: Int, margen: Float): Encuadre {
    val minLat = points.minOf { it.lat }
    val maxLat = points.maxOf { it.lat }
    val minLng = points.minOf { it.lng }
    val maxLng = points.maxOf { it.lng }
    val anchoUtil = max(1.0, ancho - 2.0 * margen)
    val altoUtil = max(1.0, alto - 2.0 * margen)

    var zoom = ZOOM_MAXIMO
    while (zoom > 1) {
        val w = mundoX(maxLng, zoom) - mundoX(minLng, zoom)
        val h = mundoY(minLat, zoom) - mundoY(maxLat, zoom) // la Y crece hacia el sur
        if (w <= anchoUtil && h <= altoUtil) break
        zoom--
    }
    // Centro de la ruta en el centro del recuadro.
    val centroX = (mundoX(minLng, zoom) + mundoX(maxLng, zoom)) / 2.0
    val centroY = (mundoY(maxLat, zoom) + mundoY(minLat, zoom)) / 2.0
    return Encuadre(zoom, centroX - ancho / 2.0, centroY - alto / 2.0)
}

/**
 * Descarga en paralelo las teselas que cubren el recuadro y avisa con cada una que llega.
 * Una tesela que falla se deja sin pintar (se ve el fondo).
 */
private suspend fun cargarTeselas(
    context: Context,
    encuadre: Encuadre,
    ancho: Int,
    alto: Int,
    alLlegar: (String, ImageBitmap) -> Unit,
) = coroutineScope {
    val maxTesela = (1 shl encuadre.zoom) - 1
    val x0 = floor(encuadre.origenX / TAM_TESELA).toInt()
    val x1 = floor((encuadre.origenX + ancho) / TAM_TESELA).toInt()
    val y0 = max(0, floor(encuadre.origenY / TAM_TESELA).toInt())
    val y1 = min(maxTesela, floor((encuadre.origenY + alto) / TAM_TESELA).toInt())
    val trabajos = (x0..x1).flatMap { x -> (y0..y1).map { y -> x to y } }.map { (x, y) ->
        async {
            // La X da la vuelta al mundo; la clave guarda la x sin ajustar para pintarla en su sitio.
            val xReal = ((x % (maxTesela + 1)) + (maxTesela + 1)) % (maxTesela + 1)
            descargarTesela(context, encuadre.zoom, xReal, y)?.let { alLlegar("$x/$y", it) }
        }
    }
    trabajos.awaitAll()
}

/** Teselas en memoria (unas 60 de 256 px), para no volver a decodificarlas al hacer scroll. */
private val cacheTeselas = LruCache<String, ImageBitmap>(60)

/**
 * Cliente HTTP de las teselas, con caché en disco de 20 MB. OpenStreetMap pide que cada app se
 * identifique con su propio User-Agent y que no se descarguen teselas de más.
 */
@Volatile private var clienteTeselas: OkHttpClient? = null

/** Cerrojo para crear el cliente una sola vez aunque lo pidan varias tarjetas a la vez. */
private val cerrojoCliente = Any()

private fun cliente(context: Context): OkHttpClient = clienteTeselas ?: synchronized(cerrojoCliente) {
    clienteTeselas ?: OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .cache(Cache(File(context.applicationContext.cacheDir, "teselas_osm"), 20L * 1024 * 1024))
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "Ruteta/1.0 (Android; projecte academic)")
                    .build(),
            )
        }
        .build()
        .also { clienteTeselas = it }
}

/** Descarga una tesela de OpenStreetMap, o null si falla (sin conexión, error HTTP…). */
private suspend fun descargarTesela(context: Context, z: Int, x: Int, y: Int): ImageBitmap? {
    val clave = "$z/$x/$y"
    cacheTeselas.get(clave)?.let { return it }
    return withContext(Dispatchers.IO) {
        try {
            val peticion = Request.Builder().url("https://tile.openstreetmap.org/$z/$x/$y.png").build()
            cliente(context).newCall(peticion).execute().use { respuesta ->
                if (!respuesta.isSuccessful) {
                    Log.w("RUTETA_MAPA", "Tesela $clave: HTTP ${respuesta.code}")
                    return@withContext null
                }
                val bytes = respuesta.body?.bytes() ?: return@withContext null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { cacheTeselas.put(clave, it) }
            }
        } catch (e: Exception) {
            Log.w("RUTETA_MAPA", "Tesela $clave: ${e.javaClass.simpleName}")
            null
        }
    }
}
