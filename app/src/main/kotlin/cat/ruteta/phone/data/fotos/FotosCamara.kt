package cat.ruteta.phone.data.fotos

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/**
 * Ficheros temporales para las fotos hechas con la cámara. La app de cámara del móvil escribe la
 * foto en uno de estos ficheros (a través del FileProvider del manifiesto) y, en cuanto se ha
 * preparado para subirla, se borra. Están en la caché, fuera de las copias de seguridad.
 */
object FotosCamara {
    private const val CARPETA = "fotos_camara"

    /** Los que tengan más de una hora son de fotos que no se llegaron a subir. */
    private const val CADUCIDAD_MS = 60 * 60 * 1000L

    /** Crea un fichero vacío para la próxima foto y devuelve su dirección para la app de cámara. */
    fun nuevoFichero(context: Context): Uri {
        val carpeta = carpeta(context)
        limpiarAntiguos(carpeta)
        val fichero = File(carpeta, "foto_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, autoridad(context), fichero)
    }

    /** Borra el fichero de una foto de la cámara. Con una foto de la galería no hace nada. */
    fun borrar(context: Context, uri: Uri) {
        if (uri.authority != autoridad(context)) return
        val nombre = uri.lastPathSegment ?: return
        File(carpeta(context), nombre).delete()
    }

    private fun autoridad(context: Context) = "${context.packageName}.fotos"

    private fun carpeta(context: Context) = File(context.cacheDir, CARPETA).apply { mkdirs() }

    private fun limpiarAntiguos(carpeta: File) {
        val limite = System.currentTimeMillis() - CADUCIDAD_MS
        carpeta.listFiles()?.filter { it.lastModified() < limite }?.forEach { it.delete() }
    }
}
