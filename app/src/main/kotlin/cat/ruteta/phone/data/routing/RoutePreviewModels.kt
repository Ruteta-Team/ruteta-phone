package cat.ruteta.phone.data.routing

import com.google.gson.annotations.SerializedName

enum class RoutingProfile(val apiValue: String, val label: String) {
    FOOT_WALKING("foot-walking", "Caminar"),
    FOOT_HIKING("foot-hiking", "Senderisme"),
}

data class WaypointDto(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
)

data class RoutePreviewRequest(
    @SerializedName("profile") val profile: String,
    @SerializedName("waypoints") val waypoints: List<WaypointDto>,
    @SerializedName("roundTrip") val roundTrip: Boolean,
)

data class GeoJsonGeometryDto(
    @SerializedName("type") val type: String = "LineString",
    @SerializedName("coordinates") val coordinates: List<List<Double>> = emptyList(),
)

data class RoutePreviewResponse(
    @SerializedName("type") val type: String = "Feature",
    @SerializedName("geometry") val geometry: GeoJsonGeometryDto? = null,
    @SerializedName("distanceMeters") val distanceMeters: Double = 0.0,
    @SerializedName("ascentMeters") val ascentMeters: Double = 0.0,
    @SerializedName("estimatedDurationSeconds") val estimatedDurationSeconds: Long = 0L,
    @SerializedName("provider") val provider: String = "openrouteservice",
)

data class RouteMetrics(
    val distanceMeters: Double,
    val ascentMeters: Double,
    val estimatedDurationSeconds: Long,
    val provider: String,
)
