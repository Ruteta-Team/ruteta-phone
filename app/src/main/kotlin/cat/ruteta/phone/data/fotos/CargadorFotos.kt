package cat.ruteta.phone.data.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import cat.ruteta.phone.data.routing.RouteNetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Descarga y guarda en memoria las fotos de Ruteta. Las fotos no son públicas: las de la API
 * («/api/v1/...») se piden con el token, como cualquier otra petición. Las de Google
 * («https://...») se piden sin token.
 *
 * No usa ninguna librería de imágenes: con OkHttp (que ya guarda en disco lo que la API deja
 * guardar) y una caché en memoria basta para las listas y el perfil.
 */
object CargadorFotos {
    /** Una octava parte de la memoria de la app, contada en bytes de los bitmaps. */
    private val memoria = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /**
     * Devuelve la foto reducida a ladoMaximo píxeles (lo justo para donde se va a mostrar), o
     * null si no se ha podido descargar.
     */
    suspend fun cargar(context: Context, url: String, ladoMaximo: Int): Bitmap? {
        val clave = "$url@$ladoMaximo"
        memoria.get(clave)?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val deLaApi = url.startsWith("/")
                val peticion = Request.Builder()
                    .url(if (deLaApi) RouteNetworkClient.DEFAULT_BASE_URL.trimEnd('/') + url else url)
                    .build()
                val cliente = if (deLaApi) FotosNetworkClient.autenticado(context) else FotosNetworkClient.sinToken
                val bytes = cliente.newCall(peticion).execute().use { respuesta ->
                    if (!respuesta.isSuccessful) return@withContext null
                    respuesta.body.bytes()
                }
                decodificar(bytes, ladoMaximo)?.also { memoria.put(clave, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Olvida las fotos de una dirección, por ejemplo al borrarla. */
    fun olvidar(url: String) {
        memoria.snapshot().keys.filter { it.startsWith("$url@") }.forEach { memoria.remove(it) }
    }

    /** Lee la imagen a un tamaño cercano al pedido, sin cargar en memoria la foto entera. */
    private fun decodificar(bytes: ByteArray, ladoMaximo: Int): Bitmap? {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, medidas)
        if (medidas.outWidth <= 0 || medidas.outHeight <= 0) return null

        var reduccion = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / (reduccion * 2) >= ladoMaximo) {
            reduccion *= 2
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = reduccion })
    }
}
