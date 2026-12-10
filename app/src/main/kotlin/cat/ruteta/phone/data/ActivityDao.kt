package cat.ruteta.phone.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ActivityDao {

    // IGNORE: si ya existe una actividad/punto con esa clave, no hace nada (idempotente).
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertActivity(activity: ActivityEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertPoints(points: List<TrackPointEntity>)

    @Insert
    abstract suspend fun insertHeartRateSamples(samples: List<HeartRateSampleEntity>)

    @Query("SELECT * FROM heart_rate_samples WHERE activityId = :id ORDER BY sampleIndex")
    abstract suspend fun getHeartRateSamples(id: String): List<HeartRateSampleEntity>

    @Query("SELECT * FROM activities WHERE id = :id")
    abstract suspend fun getActivity(id: String): ActivityEntity?

    @Query("SELECT * FROM track_points WHERE activityId = :id ORDER BY seq")
    abstract suspend fun getPoints(id: String): List<TrackPointEntity>

    @Query("SELECT COUNT(*) FROM track_points WHERE activityId = :id")
    abstract suspend fun countPoints(id: String): Int

    @Query("SELECT COALESCE(MAX(seq), -1) FROM track_points WHERE activityId = :id")
    abstract suspend fun maxSeq(id: String): Int

    /** La grabación sin terminar (grabando o en pausa), si hay alguna. */
    @Query("SELECT * FROM activities WHERE syncStatus IN ('RECORDING', 'PAUSED') ORDER BY startedAt DESC LIMIT 1")
    abstract suspend fun getRecording(): ActivityEntity?

    @Query("SELECT * FROM activities WHERE syncStatus = 'PENDING' ORDER BY startedAt")
    abstract suspend fun getPending(): List<ActivityEntity>

    @Query("UPDATE activities SET endedAt = :endedAt, syncStatus = 'PENDING', updatedAt = :now WHERE id = :id AND syncStatus IN ('RECORDING', 'PAUSED')")
    abstract suspend fun markFinished(id: String, endedAt: Long, now: Long)

    /** Cambia entre RECORDING y PAUSED. No toca actividades ya terminadas. */
    @Query("UPDATE activities SET syncStatus = :status, updatedAt = :now WHERE id = :id AND syncStatus IN ('RECORDING', 'PAUSED')")
    abstract suspend fun setRecordingState(id: String, status: SyncStatus, now: Long)

    @Query("UPDATE activities SET syncStatus = :status, attempts = attempts + :addAttempts, lastError = :error, updatedAt = :now WHERE id = :id")
    abstract suspend fun updateSync(id: String, status: SyncStatus, addAttempts: Int, error: String?, now: Long)

    /** Si la app murió en mitad de una subida, esas actividades vuelven a la cola. */
    @Query("UPDATE activities SET syncStatus = 'PENDING' WHERE syncStatus = 'SYNCING'")
    abstract suspend fun resetStuckSyncing()

    /**
     * Devuelve a la cola las actividades que la API rechazó con un 400. Se usa una sola vez,
     * para las que fallaron al enviar los tipos de actividad con los nombres antiguos.
     * Devuelve cuántas se han cambiado.
     */
    @Query("UPDATE activities SET syncStatus = 'PENDING', lastError = NULL, updatedAt = :now WHERE syncStatus = 'FAILED' AND lastError = 'HTTP 400'")
    abstract suspend fun requeueRejectedWith400(now: Long): Int

    @Query("DELETE FROM activities WHERE id = :id")
    abstract suspend fun deleteActivity(id: String)

    @Query("SELECT * FROM activities ORDER BY startedAt DESC")
    abstract fun observeAll(): Flow<List<ActivityEntity>>
}
