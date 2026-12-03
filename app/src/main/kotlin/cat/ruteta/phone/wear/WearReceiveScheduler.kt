package cat.ruteta.phone.wear

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

internal object WearReceiveScheduler {
    fun schedule(context: Context): Operation {
        val request = OneTimeWorkRequestBuilder<WearActivityReceiveWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // Si arriba un canvi mentre es llegeix el buffer, una passada posterior el recuperarà.
        return WorkManager.getInstance(context).enqueueUniqueWork(
            "ruteta-wear-receive", ExistingWorkPolicy.APPEND_OR_REPLACE, request
        )
    }
}
