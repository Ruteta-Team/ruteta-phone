package cat.ruteta.phone.wear

import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import java.util.concurrent.TimeUnit

/** Play Services valida l'IPC d'aquest servei; la lectura de l'Asset es delega al worker. */
class WearActivityListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        if (dataEvents.none {
            it.type == DataEvent.TYPE_CHANGED &&
                it.dataItem.uri.path?.startsWith(WearTransferProtocol.ACTIVITIES_PREFIX) == true
        }) return
        try {
            // El callback de Wear s'executa en un fil de treball. Esperem que l'encàrrec sigui durable.
            WearReceiveScheduler.schedule(this).result.get(10, TimeUnit.SECONDS)
        } catch (e: Exception) {
            Log.w(WearActivityReconciler.TAG, "id=unknown reason=ENQUEUE_${e.javaClass.simpleName}")
        }
    }
}
