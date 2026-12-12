package cat.ruteta.phone.data.fotos

import android.content.Context
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

/**
 * Puntos de interés de rutas y actividades, con sus fotos. Todo pasa por la API: la app nunca
 * entra en el almacenamiento de las fotos. Los errores llegan como ErrorFotos, con el texto
 * para mostrar.
 */
class PoiRepository(private val context: Context) {
    private val api get() = FotosNetworkClient.servicio(context)

    suspend fun list(owner: PoiOwner): List<RemotePoi> = llamar {
        when (owner) {
            is PoiOwner.Route -> api.routePois(owner.remoteId).cuerpo()
            is PoiOwner.Activity -> api.activityPois(owner.id).cuerpo()
        }
    }

    /**
     * Crea un punto. clientId lo pone quien llama y se reutiliza si hay que repetir la petición
     * (por ejemplo, tras cortarse la conexión), para que la API no lo duplique.
     */
    suspend fun create(
        owner: PoiOwner,
        name: String,
        description: String?,
        latitude: Double,
        longitude: Double,
        clientId: String = UUID.randomUUID().toString(),
    ): RemotePoi = llamar {
        val peticion = PoiRequest(clientId, name.trim(), description?.trim()?.ifBlank { null }, latitude, longitude)
        when (owner) {
            is PoiOwner.Route -> api.createRoutePoi(owner.remoteId, peticion).cuerpo()
            is PoiOwner.Activity -> api.createActivityPoi(owner.id, peticion).cuerpo()
        }
    }

    suspend fun delete(poiId: Long) {
        llamar { api.deletePoi(poiId).cuerpo() }
    }

    /** Prepara la foto (girada, reducida y en JPEG) y la sube al punto. */
    suspend fun uploadPhoto(poiId: Long, uri: Uri, clientId: String = UUID.randomUUID().toString()): RemotePhoto {
        val jpeg = PreparadorFotos.prepararJpeg(context, uri)
        return llamar {
            api.uploadPhoto(poiId, parteFoto(jpeg), clientId.toRequestBody(TEXTO)).cuerpo()
        }
    }

    /**
     * Sube una foto que ya está preparada en JPEG. La usa la cola de waypoints, que prepara la
     * foto al marcar el waypoint y la guarda hasta que la actividad está en el servidor.
     */
    suspend fun uploadPhotoJpeg(poiId: Long, jpeg: ByteArray, clientId: String): RemotePhoto = llamar {
        api.uploadPhoto(poiId, parteFoto(jpeg), clientId.toRequestBody(TEXTO)).cuerpo()
    }

    suspend fun deletePhoto(photo: RemotePhoto) {
        llamar { api.deletePhoto(photo.id).cuerpo() }
        CargadorFotos.olvidar(photo.url)
    }

    internal companion object {
        private val TEXTO = "text/plain".toMediaType()
        private val JPEG = "image/jpeg".toMediaType()

        /** El campo «file» del formulario, como lo espera la API. */
        fun parteFoto(jpeg: ByteArray): MultipartBody.Part =
            MultipartBody.Part.createFormData("file", "foto.jpg", jpeg.toRequestBody(JPEG))
    }
}
