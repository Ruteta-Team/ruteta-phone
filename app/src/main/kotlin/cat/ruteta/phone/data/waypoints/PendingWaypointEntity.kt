package cat.ruteta.phone.data.waypoints

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import cat.ruteta.phone.data.ActivityEntity

/**
 * Un waypoint (punto de interés) que el usuario ha marcado mientras grababa una actividad y que
 * todavía no está en el servidor.
 *
 * Mientras se graba, la actividad solo existe en el móvil, así que la API aún no acepta puntos
 * para ella. El waypoint se guarda aquí con la posición GPS del momento en que se marcó, y
 * WaypointSyncQueue lo sube cuando la actividad ya está subida. Después se borra la fila.
 *
 * Si se borra la actividad del móvil, sus waypoints pendientes se borran con ella (CASCADE).
 */
@Entity(
    tableName = "pending_waypoints",
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("activityId")],
)
data class PendingWaypointEntity(
    /** UUID del punto. Se manda como clientId a la API: si se repite la subida, no se duplica. */
    @PrimaryKey val clientId: String,
    /** Actividad (UUID local, el mismo que en la API) a la que pertenece el waypoint. */
    val activityId: String,
    val name: String,
    val description: String?,
    /** Posición GPS en el momento de pulsar «Waypoint», no la de cuando se sube. */
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
    /** JPEG ya preparado (girado y reducido) en la memoria interna de la app, o null si no hay foto. */
    val photoPath: String?,
    /** UUID de la foto, para que la API no la duplique si se repite la subida. */
    val photoClientId: String?,
    /** Id del punto en la API cuando ya se ha creado pero falta subir la foto; null si aún no existe. */
    val remotePoiId: Long? = null,
    /** Veces que ha fallado la subida (para el log). */
    val attempts: Int = 0,
    val lastError: String? = null,
)
