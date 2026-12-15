package cat.ruteta.phone.data

import androidx.room.withTransaction
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.long
import java.util.UUID

sealed interface WearImportResult {
    data class Accepted(val acknowledgment: WearAcknowledgment) : WearImportResult
    data object InvalidPayload : WearImportResult
    data object UnsupportedVersion : WearImportResult
    data object ConflictingActivity : WearImportResult
}

data class WearAcknowledgment(val activityId: String, val schemaVersion: Int)

internal class WearActivityImporter(private val database: RutetaRoomDb) {
    /** Valida també l'UUID del transport abans d'obrir la transacció de Room. */
    suspend fun importCompleted(payload: String, expectedActivityId: String? = null): WearImportResult {
        val imported = try {
            val root = Json.parseToJsonElement(payload).objectValue()
            val version = root.number("schemaVersion").int
            if (version != 1) return WearImportResult.UnsupportedVersion
            readActivity(root).also {
                require(expectedActivityId == null || it.activity.id == expectedActivityId)
            }
        } catch (_: IllegalArgumentException) {
            return WearImportResult.InvalidPayload
        } catch (_: IllegalStateException) {
            return WearImportResult.InvalidPayload
        }

        val saved = database.withTransaction {
            val dao = database.activityDao()
            val activity = imported.activity
            val existing = dao.getActivity(activity.id)
            if (existing == null) {
                check(dao.insertActivity(activity) != -1L)
                dao.insertPoints(imported.points)
                dao.insertHeartRateSamples(imported.samples)
                true
            } else {
                existing.copy(activityType = ActivityType.fromStored(existing.activityType)?.name) == activity.copy(
                    syncStatus = existing.syncStatus,
                    attempts = existing.attempts,
                    lastError = existing.lastError,
                    updatedAt = existing.updatedAt
                ) && dao.getPoints(activity.id) == imported.points &&
                    dao.getHeartRateSamples(activity.id) == imported.samples
            }
        }

        return if (saved) {
            WearImportResult.Accepted(WearAcknowledgment(imported.activity.id, 1))
        } else {
            WearImportResult.ConflictingActivity
        }
    }

    private fun readActivity(root: JsonObject): ImportedActivity {
        val id = root.string("id")
        require(UUID.fromString(id).toString().equals(id, ignoreCase = true))
        require(root.string("source") == "WEAR")
        val type = requireNotNull(ActivityType.fromStored(root.string("activityType"))).name
        val startedAt = root.number("startedAt").long
        val endedAt = root.number("endedAt").long
        require(endedAt >= startedAt)
        val duration = root.nullableNumber("activeDurationMillis")?.long
        require(duration == null || duration >= 0)

        var previousSequence = -1
        val points = root.array("trackPoints").map { element ->
            val point = element.objectValue()
            val sequence = point.number("seq").int
            val segment = point.number("segmentIndex").int
            require(sequence > previousSequence && segment >= 0)
            previousSequence = sequence
            TrackPointEntity(
                activityId = id,
                seq = sequence,
                latitude = point.number("latitude").finite().also { require(it in -90.0..90.0) },
                longitude = point.number("longitude").finite().also { require(it in -180.0..180.0) },
                altitude = point.nullableNumber("altitude")?.finite(),
                accuracy = point.nonNegative("accuracy"),
                time = point.number("time").long,
                segmentIndex = segment
            )
        }

        var previousTime = Long.MIN_VALUE
        val samples = root.array("heartRateSamples").mapIndexed { index, element ->
            val sample = element.objectValue()
            val time = sample.number("time").long
            require(time >= previousTime)
            previousTime = time
            HeartRateSampleEntity(id, index, time, sample.number("bpm").finite().also { require(it > 0) })
        }

        return ImportedActivity(
            ActivityEntity(
                id = id,
                source = ActivitySource.WEAR,
                activityType = type,
                startedAt = startedAt,
                endedAt = endedAt,
                syncStatus = SyncStatus.PENDING,
                activeDurationMillis = duration,
                activeDistanceMeters = root.nonNegative("activeDistanceMeters")
            ),
            points,
            samples
        )
    }

    private data class ImportedActivity(
        val activity: ActivityEntity,
        val points: List<TrackPointEntity>,
        val samples: List<HeartRateSampleEntity>
    )
}

private fun JsonElement.objectValue(): JsonObject = requireNotNull(this as? JsonObject)
private fun JsonObject.array(name: String): JsonArray = requireNotNull(get(name) as? JsonArray)
private fun JsonObject.primitive(name: String): JsonPrimitive = requireNotNull(get(name) as? JsonPrimitive)
private fun JsonObject.string(name: String): String = primitive(name).also { require(it.isString) }.content
private fun JsonObject.number(name: String): JsonPrimitive = requireNotNull(nullableNumber(name))
private fun JsonObject.nullableNumber(name: String): JsonPrimitive? =
    primitive(name).takeUnless { it === JsonNull }?.also {
        require(!it.isString && jsonNumber.matches(it.content))
    }
private fun JsonObject.nonNegative(name: String): Double? =
    nullableNumber(name)?.finite()?.also { require(it >= 0) }
private fun JsonPrimitive.finite(): Double =
    double.also { require(it.isFinite()) } + 0.0 // Normalitza el zero negatiu per comparar amb SQLite.

private val jsonNumber = Regex("""-?(0|[1-9][0-9]*)(\.[0-9]+)?([eE][+-]?[0-9]+)?""")
