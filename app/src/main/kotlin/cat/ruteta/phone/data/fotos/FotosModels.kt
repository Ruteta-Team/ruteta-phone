package cat.ruteta.phone.data.fotos

/**
 * Modelos de los puntos de interés, sus fotos y el perfil, con los mismos nombres de campo que la
 * API. El contrato está en ruteta-docs/API-BACKEND.md (apartados 10 y 11).
 */

/** Cuerpo de POST /api/v1/routes/{id}/pois y POST /api/v1/activities/{id}/pois. */
data class PoiRequest(
    /** UUID que pone la app: si se reenvía el mismo punto, la API no lo duplica. */
    val clientId: String,
    val name: String,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
)

/** Un punto de interés tal como lo devuelve la API, con sus fotos. */
data class RemotePoi(
    val id: Long,
    val clientId: String?,
    val name: String,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    /** true si lo ha creado el usuario: solo entonces lo puede borrar y añadirle fotos. */
    val isMine: Boolean,
    val photos: List<RemotePhoto>?,
    val createdAt: String?,
)

/** Una foto de un punto de interés. url es relativa a la API («/api/v1/photos/31») y se pide con el token. */
data class RemotePhoto(
    val id: Long,
    val clientId: String?,
    val url: String,
    val contentType: String?,
    val sizeBytes: Long,
    val createdAt: String?,
)

/** Respuesta de GET y PATCH /api/v1/yo/perfil y de PUT y DELETE /api/v1/yo/foto. */
data class RemoteProfile(
    val id: Int,
    val nombreUsuario: String,
    val nombreCompleto: String,
    val email: String,
    /**
     * La foto que hay que mostrar. Si empieza por «/», es la que ha subido el usuario y se pide a
     * la API con el token; si empieza por «https://», es la de Google y se pide sin token; null si
     * no hay foto.
     */
    val fotoPerfilUrl: String?,
    val esAdmin: Boolean,
)

/** Cuerpo de PUT /api/v1/routes/{id}/cover y PUT /api/v1/activities/{id}/cover. */
data class CoverRequest(
    /** Foto de uno de los waypoints de esa misma ruta o actividad. */
    val photoId: Long,
)

/** Cuerpo de PATCH /api/v1/yo/perfil. */
data class ProfileNameRequest(val nombreCompleto: String)

/** A qué pertenece un punto de interés: una ruta guardada en la API o una actividad subida. */
sealed interface PoiOwner {
    /** remoteId es el id numérico de la API (la ruta local se guarda como «remote_<id>»). */
    data class Route(val remoteId: Long) : PoiOwner

    /** id es el UUID de la actividad. */
    data class Activity(val id: String) : PoiOwner

    companion object {
        /**
         * La ruta de la API que corresponde a un id local, o null si la ruta solo existe en el
         * móvil (por ejemplo, una ruta de muestra): esas no pueden tener puntos de interés.
         */
        fun forRouteId(localId: String): Route? =
            localId.removePrefix("remote_").takeIf { localId.startsWith("remote_") }?.toLongOrNull()?.let(::Route)
    }
}
