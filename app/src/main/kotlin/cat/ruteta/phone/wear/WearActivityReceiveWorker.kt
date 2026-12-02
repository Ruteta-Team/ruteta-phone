package cat.ruteta.phone.wear

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cat.ruteta.phone.data.ActivityRepository
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.Wearable
import kotlin.coroutines.cancellation.CancellationException

/** Treball persistent sense requisit d'Internet: Data Layer pot funcionar per Bluetooth. */
class WearActivityReceiveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(applicationContext) !=
            ConnectionResult.SUCCESS) {
            Log.w(WearActivityReconciler.TAG, "id=unknown reason=PLAY_SERVICES_UNAVAILABLE")
            return Result.failure()
        }
        return try {
            val client = Wearable.getDataClient(applicationContext)
            val repository = ActivityRepository(applicationContext)
            val receiver = WearActivityReceiver(
                importCompleted = { payload, id -> repository.importCompleted(payload, id) },
                publishAcknowledgment = { WearActivityReconciler.publishAcknowledgment(client, it) }
            )
            if (WearActivityReconciler(client, receiver).reconcile()) Result.success() else Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(WearActivityReconciler.TAG, "id=unknown reason=${e.javaClass.simpleName} retry=true")
            Result.retry()
        }
    }
}
