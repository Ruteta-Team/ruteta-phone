package cat.ruteta.phone.wear

import android.net.Uri
import android.util.Log
import cat.ruteta.phone.data.WearAcknowledgment
import cat.ruteta.phone.data.WearImportResult
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Recupera els elements persistits; no conserva cap referència al buffer d'un callback. */
internal class WearActivityReconciler(
    private val dataClient: DataClient,
    private val receiver: WearActivityReceiver
) {
    /** Retorna false si algun error de lectura, Room o confirmació necessita un reintent. */
    suspend fun reconcile(): Boolean = withContext(Dispatchers.IO) {
        val items = dataClient.getDataItems(
            Uri.parse("wear://*${WearTransferProtocol.ACTIVITIES_PREFIX}"),
            DataClient.FILTER_PREFIX
        ).await()
        var completed = true
        try {
            for (item in items) {
                ensureActive()
                val id = WearTransferProtocol.activityId(item.uri.path)
                if (id == null) {
                    Log.w(TAG, "id=unknown reason=INVALID_PATH")
                    continue
                }
                try {
                    val response = openAsset(item)
                    val result = try {
                        val input = response.inputStream ?: throw java.io.IOException("Asset unavailable")
                        input.use { receiver.receive(id, it) }
                    } finally {
                        response.release()
                    }
                    when (result) {
                        is WearImportResult.Accepted -> Log.i(TAG, "id=$id result=ACK_STORED")
                        else -> Log.w(TAG, "id=$id reason=${result.javaClass.simpleName}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: WearPayloadException) {
                    Log.w(TAG, "id=$id reason=${e.reason}")
                } catch (e: Exception) {
                    // No es registren missatges d'excepció que puguin contenir JSON o mostres.
                    Log.w(TAG, "id=$id reason=${e.javaClass.simpleName} retry=true")
                    completed = false
                }
            }
        } finally {
            items.release()
        }
        completed
    }

    private suspend fun openAsset(item: DataItem): DataClient.GetFdForAssetResponse {
        // Admet tant PutDataRequest.putAsset com DataMap.putAsset sota la clau del contracte.
        item.assets[WearTransferProtocol.PAYLOAD_KEY]?.let { return dataClient.getFdForAsset(it).await() }
        val asset = try {
            DataMapItem.fromDataItem(item).dataMap.getAsset(WearTransferProtocol.PAYLOAD_KEY)
        } catch (_: RuntimeException) {
            // Un DataMap malformat o amb un tipus incorrecte no és un error de transport reintentable.
            null
        } ?: throw WearPayloadException(WearPayloadFailure.MISSING_ASSET)
        return dataClient.getFdForAsset(asset).await()
    }

    companion object {
        const val TAG = "RutetaWearReceive"

        suspend fun publishAcknowledgment(dataClient: DataClient, ack: WearAcknowledgment) {
            val request = PutDataMapRequest.create(WearTransferProtocol.ACKS_PREFIX + ack.activityId).apply {
                dataMap.putString("activityId", ack.activityId)
                dataMap.putInt("schemaVersion", ack.schemaVersion)
            }.asPutDataRequest().setUrgent()
            // Es conserva l'ACK per poder-lo recuperar després d'una desconnexió.
            dataClient.putDataItem(request).await()
        }
    }
}
