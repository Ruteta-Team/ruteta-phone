package cat.ruteta.phone.sync

import cat.ruteta.phone.data.ActivityDao
import cat.ruteta.phone.data.SyncStatus
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Lògica de la cua separada del worker per poder provar-la amb una base temporal. */
internal class ActivitySyncQueue(private val dao: ActivityDao, private val uploader: ActivityUploader) {
    /** Retorna true si cal reintentar alguna pujada admesa per aquest uploader. */
    suspend fun uploadPending(): Boolean {
        dao.resetStuckSyncing()
        // Es filtra abans de tocar l'estat, encara que el worker ja estigués programat.
        val pending = dao.getPending().filter { uploader.supports(it.source) }
        var needsRetry = false
        for (activity in pending) {
            dao.updateSync(activity.id, SyncStatus.SYNCING, 0, activity.lastError, now())
            val result = try {
                uploader.upload(activity, dao.getPoints(activity.id), dao.getHeartRateSamples(activity.id))
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    dao.updateSync(activity.id, SyncStatus.PENDING, 0, activity.lastError, now())
                }
                throw e
            } catch (e: Exception) {
                UploadResult.Retryable(e.javaClass.simpleName)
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
        return needsRetry
    }

    private fun now() = System.currentTimeMillis()
}
