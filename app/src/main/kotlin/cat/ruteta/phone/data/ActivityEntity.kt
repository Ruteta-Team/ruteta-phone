package cat.ruteta.phone.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** De dónde viene la actividad: grabada en el móvil o recibida del reloj. */
enum class ActivitySource { PHONE, WEAR }

/** Estado de la actividad dentro de la cola de sincronización. */
enum class SyncStatus {
    RECORDING, // se está grabando; todavía no se sube
    PAUSED,    // grabación en pausa: no se guardan puntos, pero tampoco se sube
    PENDING,   // terminada, esperando subida (o esperando reintento)
    SYNCING,   // subida en curso
    SYNCED,    // el servidor ha confirmado que la tiene
    FAILED     // error permanente: no se reintenta
}

@Entity(tableName = "activities", indices = [Index("syncStatus")])
data class ActivityEntity(
    /** UUID generado en el dispositivo al crear la actividad. Nunca cambia:
     *  es lo que permite al servidor reconocer un reintento y no duplicar. */
    @PrimaryKey val id: String,
    val source: ActivitySource,
    /** Tipo elegido en la pantalla Grabar (CAMINAR, EXCURSION). Null si no se sabe (p. ej. Wear). */
    val activityType: String? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.RECORDING,
    val attempts: Int = 0,
    val lastError: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val activeDurationMillis: Long? = null,
    val activeDistanceMeters: Double? = null
)
