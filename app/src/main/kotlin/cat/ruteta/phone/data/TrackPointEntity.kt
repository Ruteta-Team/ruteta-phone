package cat.ruteta.phone.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ColumnInfo

/** Un punto GPS del trazado. La clave (activityId, seq) hace que insertar
 *  el mismo punto dos veces no lo duplique. */
@Entity(
    tableName = "track_points",
    primaryKeys = ["activityId", "seq"],
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TrackPointEntity(
    val activityId: String,
    val seq: Int,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val accuracy: Double?,
    val time: Long,
    @ColumnInfo(defaultValue = "0") val segmentIndex: Int = 0
)
