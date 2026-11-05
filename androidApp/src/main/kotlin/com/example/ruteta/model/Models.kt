package com.example.ruteta.model

data class GpsPoint(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class Route(
    val id: String = "",
    val name: String,
    val location: String,
    val distance: String,
    val difficulty: String,
    val elevation: String,
    val authorName: String = "Ruteta Oficial",
    val authorUsername: String = "ruteta",
    val likes: Int = 12
)

data class User(
    val id: String,
    val name: String,
    val username: String,
    val bio: String,
    val location: String,
    val followersCount: Int,
    val followingCount: Int,
    val routesCount: Int,
    val isFollowing: Boolean = false,
    val initials: String = name.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("").uppercase()
)

data class CommunityPost(
    val id: String,
    val user: User,
    val title: String,
    val location: String,
    val distanceKm: Double,
    val durationText: String,
    val elevationM: Int,
    val timeAgo: String,
    val likesCount: Int,
    val isLiked: Boolean = false,
    val commentCount: Int = 0
)

data class RecordedActivity(
    val id: String,
    val title: String,
    val date: String,
    val distanceKm: Double,
    val durationSeconds: Int,
    val elevationGainM: Int,
    val points: List<GpsPoint> = emptyList()
)
