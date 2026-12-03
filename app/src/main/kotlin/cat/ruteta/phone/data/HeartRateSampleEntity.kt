package cat.ruteta.phone.data

import androidx.room.Entity
import androidx.room.ForeignKey

@Entity(
    tableName = "heart_rate_samples",
    primaryKeys = ["activityId", "sampleIndex"],
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HeartRateSampleEntity(
    val activityId: String,
    val sampleIndex: Int,
    val time: Long,
    val bpm: Double
)
