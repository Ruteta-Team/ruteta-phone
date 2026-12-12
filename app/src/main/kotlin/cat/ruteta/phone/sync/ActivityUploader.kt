package cat.ruteta.phone.sync

import cat.ruteta.phone.data.ActivityEntity
import cat.ruteta.phone.data.ActivitySource
import cat.ruteta.phone.data.HeartRateSampleEntity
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
    /** El simulador només admet PHONE. La futura API haurà d'habilitar WEAR explícitament. */
    fun supports(source: ActivitySource): Boolean = source == ActivitySource.PHONE

    /**
     * La implementació real enviarà també el pols i associarà l'activitat al compte autenticat.
     * Cal usar activity.id com a clau d'idempotència i retornar Success només amb confirmació del servidor.
     */
    suspend fun upload(
        activity: ActivityEntity,
        points: List<TrackPointEntity>,
        heartRateSamples: List<HeartRateSampleEntity>
    ): UploadResult
}

/** Qué implementación se usa. Para cambiar a la API real, solo hay que tocar esta línea. */
object Uploaders {
    var current: ActivityUploader = FakeActivityUploader
}
