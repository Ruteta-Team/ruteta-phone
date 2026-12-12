package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.SavedRouteEntity
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.time.Instant
import java.util.UUID
import retrofit2.HttpException
import retrofit2.Response

data class RouteUploadRequest(
    val clientId: String,
    val title: String,
    val description: String?,
    val difficulty: String,
    val profile: String,
    val roundTrip: Boolean,
    val isPublic: Boolean = false,
    val waypoints: List<WaypointDto>,
    val geometry: GeoJsonGeometryDto,
    val distanceMeters: Double,
    val ascentMeters: Double,
    val estimatedDurationSeconds: Long,
)

/** Publica una ruta (true) o la vuelve privada (false). */
data class RouteVisibilityRequest(val isPublic: Boolean)

/** Cuerpo de PATCH /api/v1/routes/{id} para cambiar el nombre (1 a 100 caracteres). */
data class RouteTitleRequest(val title: String)

/** Una ruta del catálogo: lo necesario para la tarjeta, sin el trazado. */
data class PublicRoute(
    val id: Long,
    val title: String,
    val difficulty: String,
    val distanceMeters: Double,
    val ascentMeters: Double,
    val estimatedDurationSeconds: Long?,
    /** A cuántos metros empieza, o null si no se ha enviado la ubicación. */
    val distanceFromUserMeters: Double?,
    val author: PublicRouteAuthor,
    val isMine: Boolean,
)

data class PublicRouteAuthor(val username: String)

data class RemoteSavedRoute(
    val id: Long,
    val clientId: String?,
    val title: String,
    val description: String?,
    val difficulty: String,
    val profile: String?,
    val roundTrip: Boolean,
    val distanceMeters: Double,
    val ascentMeters: Double,
    val estimatedDurationSeconds: Long?,
    val geometry: GeoJsonGeometryDto?,
    val waypoints: List<WaypointDto>?,
    val createdAt: String,
    val isPublic: Boolean = false,
    /** Solo viene en el detalle, no en el listado. */
    val isMine: Boolean = true,
    /** Foto de portada elegida («/api/v1/photos/31»), o null. Campo nuevo del contrato de portada. */
    val coverPhotoUrl: String? = null,
)

internal fun <T> Response<T>.requireRouteBody(): T {
    if (!isSuccessful) throw HttpException(this)
    return body() ?: throw java.io.IOException("Resposta de ruta buida")
}

internal fun SavedRouteEntity.uploadRequest(roundTrip: Boolean): RouteUploadRequest {
    val root = JsonParser.parseString(geoJsonGeometry).asJsonObject
    val geometry = Gson().fromJson(
        if (root.has("geometry")) root.get("geometry") else root,
        GeoJsonGeometryDto::class.java,
    )
    val waypoints = waypointsJson?.let { json ->
        JsonParser.parseString(json).asJsonArray.map { element ->
            val point = element.asJsonObject
            WaypointDto(
                (point.get("latitude") ?: point.get("lat")).asDouble,
                (point.get("longitude") ?: point.get("lng")).asDouble,
            )
        }
    } ?: listOf(geometry.coordinates.first(), geometry.coordinates.last()).map {
        WaypointDto(it[1], it[0])
    }
    val clientId = runCatching { UUID.fromString(id).toString() }
        .getOrElse { UUID.nameUUIDFromBytes(id.toByteArray(Charsets.UTF_8)).toString() }
    val apiDifficulty = when (difficulty.lowercase()) {
        "facil", "fácil", "fàcil" -> "FACIL"
        "dificil", "difícil" -> "DIFICIL"
        else -> "MODERADA"
    }
    return RouteUploadRequest(clientId, title, description, apiDifficulty, profile, roundTrip,
        isPublic = isPublic,
        waypoints = waypoints, geometry = geometry, distanceMeters = distanceMeters,
        ascentMeters = ascentMeters, estimatedDurationSeconds = estimatedDurationSeconds)
}

internal fun RemoteSavedRoute.toSavedEntity(): SavedRouteEntity {
    val geometry = requireNotNull(geometry) { "Falta el traçat de la ruta" }
    val gson = Gson()
    return SavedRouteEntity(
        id = "remote_$id",
        title = title,
        description = description,
        difficulty = difficulty,
        profile = profile ?: "foot-walking",
        distanceMeters = distanceMeters,
        ascentMeters = ascentMeters,
        estimatedDurationSeconds = estimatedDurationSeconds ?: 0,
        geoJsonGeometry = gson.toJson(mapOf("type" to "Feature", "geometry" to geometry)),
        waypointsJson = gson.toJson(waypoints),
        elevationProfileJson = gson.toJson(geometry.coordinates.mapNotNull { it.getOrNull(2) }),
        isPublic = isPublic,
        isMine = isMine,
        createdAt = Instant.parse(createdAt).toEpochMilli(),
    )
}
