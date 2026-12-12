package cat.ruteta.phone.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad de Room para persistir rutas locales guardadas/descargadas en la app (ruteta_room.db).
 * Permite visualizar el trazado y metadatos sin necesidad de cobertura de internet.
 */
@Entity(tableName = "saved_routes")
data class SavedRouteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String? = null,
    val distanceMeters: Double = 0.0,
    val ascentMeters: Double = 0.0,
    val estimatedDurationSeconds: Long = 0L,
    val difficulty: String = "Moderada",
    val profile: String = "foot-walking",
    /** Geometría GeoJSON completa del trazado (Feature / LineString) en formato JSON string. */
    val geoJsonGeometry: String,
    /** Perfil de elevación serializado como JSON string. */
    val elevationProfileJson: String? = null,
    /** Lista de waypoints elegidos por el usuario serializados en JSON. */
    val waypointsJson: String? = null,
    val isDownloadedOffline: Boolean = true,
    val isPublic: Boolean = false,
    val isMine: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
