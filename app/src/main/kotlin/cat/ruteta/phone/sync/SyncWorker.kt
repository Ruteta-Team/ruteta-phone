package cat.ruteta.phone.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.activities.ActivityNetworkClient
import cat.ruteta.phone.data.activities.toUploadApiValue

/** Executa la cua de pujada amb les restriccions de xarxa de SyncScheduler. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Log.i("RUTETA_SYNC", "Intent #${runAttemptCount + 1}")
        val session = SesionStore(applicationContext)
        if (session.tokenAcceso() == null) return Result.retry()
        val uploader = RemoteActivityUploader(
            ActivityNetworkClient.create(session),
            temporaryHealthConsent = applicationContext.applicationInfo.flags and
                android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0,
        )
        val dao = RutetaRoomDb.get(applicationContext).activityDao()
        requeueOldTypeFailures(dao)
        val queue = ActivitySyncQueue(dao, uploader)
        return if (queue.uploadPending()) Result.retry() else Result.success()
    }

    /**
     * Una sola vez por instalación: mientras la app enviaba `CARRERA` y `EXCURSION`, la API
     * nueva las rechazaba con 400 y quedaban en FAILED para siempre. Ahora que se envían
     * `RUNNING` y `WALKING`, vuelven a la cola. No se repite para no reintentar sin fin
     * actividades que fallen con 400 por otro motivo.
     */
    private suspend fun requeueOldTypeFailures(dao: cat.ruteta.phone.data.ActivityDao) {
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_REQUEUED_ENGLISH_TYPES, false)) return
        val count = dao.requeueRejectedWith400(System.currentTimeMillis())
        prefs.edit().putBoolean(KEY_REQUEUED_ENGLISH_TYPES, true).apply()
        if (count > 0) Log.i("RUTETA_SYNC", "$count actividades rechazadas con 400 vuelven a la cola")
    }

    private companion object {
        const val PREFS = "ruteta_sync"
        const val KEY_REQUEUED_ENGLISH_TYPES = "requeued_english_activity_types"
    }
}

internal class RemoteActivityUploader(
    private val api: cat.ruteta.phone.data.activities.ActivityApiService,
    private val temporaryHealthConsent: Boolean = false,
) : ActivityUploader {
    override fun supports(source: cat.ruteta.phone.data.ActivitySource): Boolean = true

    override suspend fun upload(
        activity: cat.ruteta.phone.data.ActivityEntity,
        points: List<cat.ruteta.phone.data.TrackPointEntity>,
        heartRateSamples: List<cat.ruteta.phone.data.HeartRateSampleEntity>,
    ): UploadResult {
        if (!supports(activity.source)) return UploadResult.Permanent("Origen no admès")
        val end = activity.endedAt ?: return UploadResult.Permanent("Activitat sense finalització")
        val type = cat.ruteta.phone.data.ActivityType.fromStored(activity.activityType)
            ?: cat.ruteta.phone.data.ActivityType.WALKING
        val request = cat.ruteta.phone.data.activities.ActivityUploadRequest(
            source = activity.source.name,
            activityType = type.toUploadApiValue(),
            startedAt = activity.startedAt,
            endedAt = end,
            activeDurationMillis = activity.activeDurationMillis,
            activeDistanceMeters = activity.activeDistanceMeters,
            heartRateSamples = if (activity.source == cat.ruteta.phone.data.ActivitySource.WEAR) {
                heartRateSamples.map { sample ->
                    cat.ruteta.phone.data.activities.ActivityUploadHeartRate(sample.time, sample.bpm)
                }
            } else {
                null
            },
            trackPoints = points.map { point ->
                cat.ruteta.phone.data.activities.ActivityUploadPoint(
                    seq = point.seq,
                    segmentIndex = point.segmentIndex,
                    time = point.time,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    altitude = point.altitude,
                    accuracy = point.accuracy,
                )
            },
        )
        // Temporary development bypass requested for testing watch uploads.
        if (temporaryHealthConsent &&
            activity.source == cat.ruteta.phone.data.ActivitySource.WEAR &&
            heartRateSamples.isNotEmpty()
        ) {
            val consent = api.setHealthConsent(
                cat.ruteta.phone.data.activities.HealthConsentRequest(otorgado = true),
            )
            consent.errorBody()?.close()
            if (!consent.isSuccessful) {
                return UploadResult.Retryable("Consentiment de salut HTTP ${consent.code()}")
            }
        }
        val response = api.uploadActivity(activity.id, request)
        val status = response.code()
        response.errorBody()?.close()
        return when (status) {
            200, 201 -> if (response.body()?.id.equals(activity.id, ignoreCase = true)) {
                UploadResult.Success
            } else {
                UploadResult.Retryable("Resposta sense confirmació de l'activitat")
            }
            401, 403, 408, 429, in 500..599 -> UploadResult.Retryable("HTTP $status")
            else -> UploadResult.Permanent("HTTP $status")
        }
    }
}
