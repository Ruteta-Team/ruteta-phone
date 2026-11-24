package cat.ruteta.phone.sync

import cat.ruteta.phone.data.ActivityEntity
import cat.ruteta.phone.data.TrackPointEntity

/** Resultado de intentar subir una actividad. Hay que acordarlo con Amos. */
sealed interface UploadResult {
    /** El servidor confirma que la tiene (incluido "ya la tenía"). Sale de la cola. */
    data object Success : UploadResult
    /** Fallo temporal (sin red, servidor caído, timeout). Se reintenta más tarde. */
    data class Retryable(val reason: String) : UploadResult
    /** Fallo que no se arregla reintentando (datos inválidos). Se marca como FAILED. */
    data class Permanent(val reason: String) : UploadResult
}

/** Lo que sabe hacer "el servidor". Hoy hay una versión falsa; cuando Amos tenga la API, se añade la real. */
interface ActivityUploader {
    suspend fun upload(activity: ActivityEntity, points: List<TrackPointEntity>): UploadResult
}

/** Qué implementación se usa. Para cambiar a la API real, solo hay que tocar esta línea. */
object Uploaders {
    var current: ActivityUploader = FakeActivityUploader
}
