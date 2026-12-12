package cat.ruteta.phone.data.waypoints

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Acceso a la cola local de waypoints pendientes de subir (tabla pending_waypoints). */
@Dao
interface PendingWaypointDao {
    /** IGNORE: guardar dos veces el mismo clientId no lo duplica. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(waypoint: PendingWaypointEntity)

    /** Todos los pendientes, del más antiguo al más nuevo, para subirlos en orden. */
    @Query("SELECT * FROM pending_waypoints ORDER BY createdAt")
    suspend fun getAll(): List<PendingWaypointEntity>

    /** Cuántos waypoints lleva marcados la actividad que se está grabando (se ve en pantalla). */
    @Query("SELECT COUNT(*) FROM pending_waypoints WHERE activityId = :activityId")
    fun observeCount(activityId: String): Flow<Int>

    /** Los waypoints pendientes de una actividad, para dibujarlos en el mapa de la grabación. */
    @Query("SELECT * FROM pending_waypoints WHERE activityId = :activityId ORDER BY createdAt")
    fun observeForActivity(activityId: String): Flow<List<PendingWaypointEntity>>

    /** Guarda el id de la API cuando el punto ya existe allí pero falta la foto. */
    @Query("UPDATE pending_waypoints SET remotePoiId = :poiId WHERE clientId = :clientId")
    suspend fun setRemotePoiId(clientId: String, poiId: Long)

    /** Apunta un fallo de subida para poder verlo en el log y reintentar más tarde. */
    @Query("UPDATE pending_waypoints SET attempts = attempts + 1, lastError = :error WHERE clientId = :clientId")
    suspend fun markFailed(clientId: String, error: String?)

    @Query("DELETE FROM pending_waypoints WHERE clientId = :clientId")
    suspend fun delete(clientId: String)
}
