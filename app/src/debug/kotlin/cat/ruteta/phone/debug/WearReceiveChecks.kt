package cat.ruteta.phone.debug

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.Room
import cat.ruteta.phone.data.ActivityEntity
import cat.ruteta.phone.data.ActivitySource
import cat.ruteta.phone.data.HeartRateSampleEntity
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SyncStatus
import cat.ruteta.phone.data.TrackPointEntity
import cat.ruteta.phone.data.WearAcknowledgment
import cat.ruteta.phone.data.WearActivityImporter
import cat.ruteta.phone.data.WearImportResult
import cat.ruteta.phone.sync.ActivitySyncQueue
import cat.ruteta.phone.sync.ActivityUploader
import cat.ruteta.phone.sync.FakeActivityUploader
import cat.ruteta.phone.sync.UploadResult
import cat.ruteta.phone.wear.WearActivityReceiver
import cat.ruteta.phone.wear.WearActivityReconciler
import cat.ruteta.phone.wear.WearPayloadException
import cat.ruteta.phone.wear.WearPayloadFailure
import cat.ruteta.phone.wear.WearPayloadReader
import cat.ruteta.phone.wear.WearTransferProtocol
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Comprovacions executables al mòbil, amb dades sintètiques i una base temporal. */
internal object WearReceiveChecks {
    suspend fun verify(context: Context) {
        verifyBoundedReading()
        val id = UUID.randomUUID().toString()
        val fixture = context.assets.open("wear-activity-v1.json").bufferedReader().use { it.readText() }
        val payload = fixture.replace("a83d3703-8cb0-4d27-89ba-3f3ad694ac50", id)
        check(WearTransferProtocol.activityId(WearTransferProtocol.ACTIVITIES_PREFIX + id) == id)
        check(WearTransferProtocol.activityId(WearTransferProtocol.ACTIVITIES_PREFIX + id + "/extra") == null)
        check(WearTransferProtocol.activityId("/ruteta/activities/v2/$id") == null)
        val name = "wear-receive-probe-$id.db"
        fun openDatabase() = Room.databaseBuilder(context, RutetaRoomDb::class.java, name).build()
        var database = openDatabase()
        try {
            val confirmations = mutableListOf<WearAcknowledgment>()
            var failNextConfirmation = true
            val receiver = WearActivityReceiver(
                importCompleted = { json, expected -> WearActivityImporter(database).importCompleted(json, expected) },
                publishAcknowledgment = { ack ->
                    // L'ACK només pot arribar quan la transacció ja és visible.
                    check(database.activityDao().getActivity(ack.activityId)?.syncStatus == SyncStatus.PENDING)
                    check(database.activityDao().getPoints(ack.activityId).size == 4)
                    check(database.activityDao().getHeartRateSamples(ack.activityId).size == 2)
                    if (failNextConfirmation) {
                        failNextConfirmation = false
                        throw IOException("Interrupció sintètica després del commit")
                    }
                    confirmations.add(ack)
                }
            )
            suspend fun receive(json: String, expected: String = id): WearImportResult =
                json.byteInputStream().use { receiver.receive(expected, it) }

            check(runCatching { receive(payload) }.exceptionOrNull() is IOException)
            check(confirmations.isEmpty())
            // Recrea Room per comprovar que el commit sobreviu a la fallada de confirmació.
            database.close()
            database = openDatabase()
            val ack = WearAcknowledgment(id, 1)
            check(receive(payload) == WearImportResult.Accepted(ack))
            check(receive(payload) == WearImportResult.Accepted(ack))
            check(confirmations == listOf(ack, ack))
            val dao = database.activityDao()
            val original = checkNotNull(dao.getActivity(id))
            val points = dao.getPoints(id)
            val samples = dao.getHeartRateSamples(id)
            check(original.syncStatus == SyncStatus.PENDING && original.attempts == 0)
            check(dao.observeAll().first().size == 1)
            check(points.map { it.segmentIndex } == listOf(0, 0, 1, 1))
            check(samples.map { it.bpm } == listOf(142.0, 138.5))

            check(receive(payload.replace("138.5", "139.5")) == WearImportResult.ConflictingActivity)
            check(receive(payload.replace("41.001", "91.001")) == WearImportResult.InvalidPayload)
            check(receive(payload.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")) ==
                WearImportResult.UnsupportedVersion)
            check(receive(payload, UUID.randomUUID().toString()) == WearImportResult.InvalidPayload)
            check(receive("{") == WearImportResult.InvalidPayload)
            check(runCatching {
                byteArrayOf(0xc3.toByte(), 0x28).inputStream().use { receiver.receive(id, it) }
            }.exceptionOrNull() is WearPayloadException)
            check(confirmations == listOf(ack, ack))
            check(dao.getActivity(id) == original && dao.getPoints(id) == points &&
                dao.getHeartRateSamples(id) == samples)
            Log.i(TAG, "PASS: commit durable, reenviament idèntic, rebuig sense ACK i sense canvis")

            val uploaded = mutableListOf<String>()
            val phoneId = UUID.randomUUID().toString()
            dao.insertActivity(ActivityEntity(
                id = phoneId, source = ActivitySource.PHONE, startedAt = 1, endedAt = 2,
                syncStatus = SyncStatus.PENDING
            ))
            val uploader = object : ActivityUploader {
                override suspend fun upload(
                    activity: ActivityEntity,
                    points: List<TrackPointEntity>,
                    heartRateSamples: List<HeartRateSampleEntity>
                ): UploadResult {
                    uploaded.add(activity.id)
                    return UploadResult.Success
                }
            }
            check(!ActivitySyncQueue(dao, uploader).uploadPending())
            check(uploaded == listOf(phoneId))
            check(dao.getActivity(phoneId)?.syncStatus == SyncStatus.SYNCED)
            check(dao.getActivity(id) == original)
            check(!FakeActivityUploader.supports(ActivitySource.WEAR))
            check(runCatching { FakeActivityUploader.upload(original, points, samples) }
                .exceptionOrNull() is IllegalStateException)
            Log.i(TAG, "PASS: cua PHONE operativa; WEAR continua PENDING amb intents=0")

            verifyStoredAcknowledgment(context, ack)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    private fun verifyBoundedReading() {
        check(WearPayloadReader.read("à".byteInputStream(), maxBytes = 2) == "à")
        val invalid = runCatching { WearPayloadReader.read(byteArrayOf(0xc3.toByte()).inputStream()) }
            .exceptionOrNull() as? WearPayloadException
        check(invalid?.reason == WearPayloadFailure.INVALID_UTF8)
        val input = CountingInputStream(WearTransferProtocol.MAX_PAYLOAD_BYTES + 100)
        val tooLarge = runCatching { WearPayloadReader.read(input) }.exceptionOrNull() as? WearPayloadException
        check(tooLarge?.reason == WearPayloadFailure.TOO_LARGE)
        check(input.consumed == WearTransferProtocol.MAX_PAYLOAD_BYTES + 1)
        Log.i(TAG, "PASS: UTF-8 estricte i lectura aturada a 16 MiB + 1 byte")
    }

    private suspend fun verifyStoredAcknowledgment(context: Context, ack: WearAcknowledgment) {
        val client = Wearable.getDataClient(context)
        val uri = Uri.parse("wear://*${WearTransferProtocol.ACKS_PREFIX}${ack.activityId}")
        try {
            repeat(2) { WearActivityReconciler.publishAcknowledgment(client, ack) }
            val items = client.getDataItems(uri, DataClient.FILTER_LITERAL).await()
            try {
                check(items.count == 1)
                val data = DataMapItem.fromDataItem(items[0]).dataMap
                check(data.getString("activityId") == ack.activityId && data.getInt("schemaVersion") == 1)
            } finally {
                items.release()
            }
            Log.i(TAG, "PASS: el mateix DataItem ACK continua disponible després de publicar-lo dos cops")
        } finally {
            // Només s'elimina l'ACK sintètic d'aquesta prova; els ACK reals es conserven.
            client.deleteDataItems(uri, DataClient.FILTER_LITERAL).await()
        }
    }

    private class CountingInputStream(private val length: Int) : InputStream() {
        var consumed: Int = 0
            private set

        override fun read(): Int = if (consumed == length) -1 else { consumed++; 32 }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (consumed == this.length) return -1
            val count = minOf(length, this.length - consumed)
            buffer.fill(32, offset, offset + count)
            consumed += count
            return count
        }
    }

    private const val TAG = "RutetaWearReceiveProbe"
}
