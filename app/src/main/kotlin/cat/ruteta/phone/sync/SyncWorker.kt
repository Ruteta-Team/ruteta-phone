package cat.ruteta.phone.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cat.ruteta.phone.data.RutetaRoomDb

/** Executa la cua de pujada amb les restriccions de xarxa de SyncScheduler. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Log.i("RUTETA_SYNC", "Intent #${runAttemptCount + 1}")
        val queue = ActivitySyncQueue(RutetaRoomDb.get(applicationContext).activityDao(), Uploaders.current)
        return if (queue.uploadPending()) Result.retry() else Result.success()
    }
}
