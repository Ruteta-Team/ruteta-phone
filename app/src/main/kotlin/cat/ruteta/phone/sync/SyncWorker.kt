package cat.ruteta.phone.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SyncStatus
import kotlin.coroutines.cancellation.CancellationException

/** Vacía la cola: intenta subir todas las actividades PENDING. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = RutetaRoomDb.get(applicationContext).activityDao()
        val uploader = Uploaders.current

        dao.resetStuckSyncing()
        val pending = dao.getPending()
        Log.i(TAG, "Intento #${runAttemptCount + 1}: ${pending.size} actividades en cola")

        var needsRetry = false
        for (activity in pending) {
            dao.updateSync(activity.id, SyncStatus.SYNCING, 0, activity.lastError, now())
            val points = dao.getPoints(activity.id)

            val result = try {
                uploader.upload(activity, points)
            } catch (e: CancellationException) {
                dao.updateSync(activity.id, SyncStatus.PENDING, 0, activity.lastError, now())
                throw e
            } catch (e: Exception) {
                UploadResult.Retryable(e.message ?: e.javaClass.simpleName)
            }

            when (result) {
                is UploadResult.Success ->
                    dao.updateSync(activity.id, SyncStatus.SYNCED, 1, null, now())
                is UploadResult.Retryable -> {
                    dao.updateSync(activity.id, SyncStatus.PENDING, 1, result.reason, now())
                    needsRetry = true
                }
                is UploadResult.Permanent ->
                    dao.updateSync(activity.id, SyncStatus.FAILED, 1, result.reason, now())
            }
        }

        return if (needsRetry) Result.retry() else Result.success()
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val TAG = "RUTETA_SYNC"
    }
}
