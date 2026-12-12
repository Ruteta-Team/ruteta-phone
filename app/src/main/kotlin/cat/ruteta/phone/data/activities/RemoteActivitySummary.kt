package cat.ruteta.phone.data.activities

/** GET /api/v1/activities. Dates are epoch milliseconds; durations are seconds.
 * The endpoint returns at most 500 summaries for the authenticated user.
 */
data class RemoteActivitySummary(
    val id: String,
    val source: String,
    val activityType: String,
    val title: String,
    val startedAt: Long,
    val endedAt: Long,
    val totalDurationSeconds: Long,
    val activeDurationSeconds: Long,
    val distanceMeters: Long,
    val ascentMeters: Long,
    val descentMeters: Long,
    val averageHeartRate: Double?,
    val maxHeartRate: Double?,
    val trackPointCount: Int,
    val heartRateSampleCount: Int,
    /** Foto de portada elegida («/api/v1/photos/31»), o null. Campo nuevo del contrato de portada. */
    val coverPhotoUrl: String? = null,
)
