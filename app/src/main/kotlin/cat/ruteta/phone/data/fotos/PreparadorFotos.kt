package cat.ruteta.phone.data.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Prepara una foto de la galería para subirla: la gira como se tiene que ver, la reduce y la
 * vuelve a comprimir en JPEG.
 *
 * Hace falta porque la API quita de los JPEG el EXIF (donde va la ubicación GPS) y con él se
 * pierde la orientación. ImageDecoder ya aplica la orientación al leer la foto, así que la que se
 * sube va derecha. De paso pasa de 4 a 8 MB a unos cientos de KB.
 */
object PreparadorFotos {
    /** Lado largo máximo, en píxeles. Basta para verla a pantalla completa en el móvil. */
    const val LADO_MAXIMO = 1920

    /** Calidad JPEG. Con 85 no se notan defectos y ocupa poco. */
    const val CALIDAD = 85

    /** La API admite hasta 5 MB; se deja margen por si acaso. */
    private const val MAXIMO_BYTES = 4_500_000

    /** Devuelve el JPEG listo para subir. Lanza ErrorFotos si la imagen no se puede leer. */
    suspend fun prepararJpeg(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val bitmap = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val ancho = info.size.width
                val alto = info.size.height
                val escala = LADO_MAXIMO.toDouble() / max(ancho, alto)
                if (escala < 1.0) {
                    decoder.setTargetSize(
                        (ancho * escala).roundToInt().coerceAtLeast(1),
                        (alto * escala).roundToInt().coerceAtLeast(1),
                    )
                }
                // Un bitmap de hardware no se puede pintar en un Canvas para quitarle la transparencia.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (e: Exception) {
            throw ErrorFotos(0, "FOTO_NO_VALIDA", "No s'ha pogut llegir la foto.")
        } finally {
            // Si la foto se hizo con la cámara, el fichero temporal ya no hace falta: la imagen
            // está en memoria. Con una foto de la galería no se borra nada.
            FotosCamara.borrar(context, uri)
        }

        val opaco = sinTransparencia(bitmap)
        try {
            var calidad = CALIDAD
            var bytes = comprimir(opaco, calidad)
            // Una foto muy detallada podría pasar del límite: se baja la calidad hasta que quepa.
            while (bytes.size > MAXIMO_BYTES && calidad > 50) {
                calidad -= 10
                bytes = comprimir(opaco, calidad)
            }
            bytes
        } finally {
            if (opaco !== bitmap) opaco.recycle()
            bitmap.recycle()
        }
    }

    private fun comprimir(bitmap: Bitmap, calidad: Int): ByteArray =
        ByteArrayOutputStream().use { salida ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
            salida.toByteArray()
        }

    /** Un PNG con transparencia saldría con el fondo negro en JPEG: se pinta sobre blanco. */
    private fun sinTransparencia(bitmap: Bitmap): Bitmap {
        if (!bitmap.hasAlpha()) return bitmap
        val fondo = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(fondo).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, 0f, 0f, null)
        }
        return fondo
    }
}
