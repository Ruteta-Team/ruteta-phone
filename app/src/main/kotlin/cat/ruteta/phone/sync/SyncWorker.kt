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
        val queue = ActivitySyncQueue(RutetaRoomDb.get(applicationContext).activityDao(), uploader)
        return if (queue.uploadPending()) Result.retry() else Result.success()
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
