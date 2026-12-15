package cat.ruteta.phone.data.routing

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Ruta convertida desde una actividad que aún no está en el servidor (tabla pending_routes).
 * La ruta ya se ve y se puede hacer desde saved_routes («local_<clientId>»); esta fila guarda la
 * petición de POST /api/v1/routes para que RouteSyncQueue la suba cuando haya conexión.
 */
@Entity(tableName = "pending_routes")
data class PendingRouteEntity(
    /** UUID de la conversión: clientId de la subida (los reintentos no duplican). */
    @PrimaryKey val clientId: String,
    /** Id de la fila de saved_routes que se sustituye por la del servidor al subirla. */
    val localRouteId: String,
    /** RouteUploadRequest en JSON. */
    val requestJson: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
    /** El servidor la rechazó de forma definitiva: ya no se reintenta y la ruta queda solo en el móvil. */
    val failed: Boolean = false,
)

@Dao
abstract class PendingRouteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(route: PendingRouteEntity)

    /** Las que hay que subir, de la más antigua a la más nueva. */
    @Query("SELECT * FROM pending_routes WHERE failed = 0 ORDER BY createdAt")
    abstract suspend fun getPending(): List<PendingRouteEntity>

    @Query("UPDATE pending_routes SET attempts = attempts + 1, lastError = :error WHERE clientId = :clientId")
    abstract suspend fun markAttempt(clientId: String, error: String?)

    @Query("UPDATE pending_routes SET attempts = attempts + 1, lastError = :error, failed = 1 WHERE clientId = :clientId")
    abstract suspend fun markFailed(clientId: String, error: String?)

    @Query("DELETE FROM pending_routes WHERE clientId = :clientId")
    abstract suspend fun delete(clientId: String)
}
