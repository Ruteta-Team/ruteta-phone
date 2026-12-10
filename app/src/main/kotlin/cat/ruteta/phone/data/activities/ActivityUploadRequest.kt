package cat.ruteta.phone.data.activities

import cat.ruteta.phone.data.ActivityType

internal data class ActivityUploadRequest(
    val source: String,
    val activityType: String,
    val startedAt: Long,
    val endedAt: Long,
    val activeDurationMillis: Long?,
    val activeDistanceMeters: Double?,
    val trackPoints: List<ActivityUploadPoint>,
    val heartRateSamples: List<ActivityUploadHeartRate>? = null,
)

internal data class ActivityUploadHeartRate(val time: Long, val bpm: Double)

internal data class ActivityUploadPoint(
    val seq: Int,
    val segmentIndex: Int,
    val time: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val accuracy: Double?,
)

/** Temporary wire names. Change this mapping when the backend switches to English enums. */
internal fun ActivityType.toUploadApiValue(): String = when (this) {
    ActivityType.RUNNING -> "RUNNING"
    ActivityType.WALKING -> "WALKING"
    //ActivityType.CYCLING -> "CYCLING"
}
