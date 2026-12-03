package cat.ruteta.phone.debug

import android.util.Log
import androidx.room.Room
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.WearActivityImporter
import cat.ruteta.phone.data.WearImportResult
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

class DataLayerProbeService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == "/ruteta/debug/activity-v1") {
            receiveActivity(event)
            return
        }
        if (event.path != "/ruteta/debug/ping") return

        Log.i("RutetaDataLayer", "PING received: ${event.data.decodeToString()}")
        Wearable.getMessageClient(this)
            .sendMessage(event.sourceNodeId, "/ruteta/debug/pong", event.data)
            .addOnFailureListener { Log.e("RutetaDataLayer", "PONG failed", it) }
    }

    private fun receiveActivity(event: MessageEvent) {
        // The Data Layer delivers this callback on its worker thread.
        val database = Room.databaseBuilder(this, RutetaRoomDb::class.java, "wear-transfer-probe.db")
            .addMigrations(RutetaRoomDb.MIGRATION_1_2)
            .build()
        try {
            val response = runBlocking {
                val result = WearActivityImporter(database).importCompleted(event.data.decodeToString())
                if (result !is WearImportResult.Accepted) {
                    Log.w("RutetaDataLayer", "Activity rejected: $result")
                    return@runBlocking null
                }

                val ack = result.acknowledgment
                val dao = database.activityDao()
                val activities = dao.getActivity(ack.activityId)
                val points = dao.getPoints(ack.activityId)
                val samples = dao.getHeartRateSamples(ack.activityId)
                checkNotNull(activities)
                Log.i("RutetaDataLayer", "Stored ${ack.activityId}: ${points.size} GPS points, segments ${points.map { it.segmentIndex }.distinct()}, ${samples.size} pulse samples")
                JSONObject()
                    .put("activityId", ack.activityId)
                    .put("schemaVersion", ack.schemaVersion)
                    .toString()
                    .encodeToByteArray()
            } ?: return
            Wearable.getMessageClient(this)
                .sendMessage(event.sourceNodeId, "/ruteta/debug/activity-ack", response)
                .addOnFailureListener { Log.e("RutetaDataLayer", "Activity ACK failed", it) }
        } catch (e: Exception) {
            Log.e("RutetaDataLayer", "Activity probe failed", e)
        } finally {
            database.close()
        }
    }
}
