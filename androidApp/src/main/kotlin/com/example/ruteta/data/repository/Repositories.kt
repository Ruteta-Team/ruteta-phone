package com.example.ruteta.data.repository

import com.example.ruteta.model.CommunityPost
import com.example.ruteta.model.RecordedActivity
import com.example.ruteta.model.Route
import com.example.ruteta.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Repositorio para la gestión de catálogo de rutas de montaña.
 */
interface RouteRepository {
    fun getRoutes(): Flow<List<Route>>
    suspend fun filterRoutes(query: String, difficulty: String): List<Route>
}

class DefaultRouteRepository : RouteRepository {
    private val _routes = MutableStateFlow(sampleRoutes)
    override fun getRoutes(): Flow<List<Route>> = _routes.asStateFlow()

    override suspend fun filterRoutes(query: String, difficulty: String): List<Route> =
        withContext(Dispatchers.Default) {
            val list = _routes.value
            list.filter { route ->
                val matchesQuery = query.isBlank() ||
                        route.name.contains(query, ignoreCase = true) ||
                        route.location.contains(query, ignoreCase = true)
                val matchesDifficulty = difficulty == "Todas" || route.difficulty == difficulty
                matchesQuery && matchesDifficulty
            }
        }

    companion object {
        val sampleRoutes = listOf(
            Route("r1", "Puig de Massanella", "Escorca, Mallorca", "12,4 km", "Difícil", "+850 m"),
            Route("r2", "Castell d'Alaró", "Alaró, Mallorca", "7,2 km", "Media", "+430 m"),
            Route("r3", "Camí des Correu", "Esporles, Mallorca", "8,5 km", "Media", "+320 m"),
            Route("r4", "Paseo de Cala Major", "Palma, Mallorca", "3,2 km", "Fácil", "+40 m"),
            Route("r5", "Barranc de Biniaraix", "Sóller, Mallorca", "9,8 km", "Media", "+620 m"),
            Route("r6", "Torrent de Pareis", "Sa Calobra, Mallorca", "7,1 km", "Difícil", "+380 m")
        )
    }
}

/**
 * Repositorio de la red social de senderistas: búsqueda de usuarios y feed comunitario.
 */
interface CommunityRepository {
    fun getUsers(): Flow<List<User>>
    fun getPosts(): Flow<List<CommunityPost>>
    suspend fun searchUsers(query: String): List<User>
    fun toggleFollow(userId: String)
    fun toggleLike(postId: String)
    fun addPost(post: CommunityPost)
}

class DefaultCommunityRepository : CommunityRepository {
    private val _users = MutableStateFlow(initialUsers)
    override fun getUsers(): Flow<List<User>> = _users.asStateFlow()

    private val _posts = MutableStateFlow(initialPosts)
    override fun getPosts(): Flow<List<CommunityPost>> = _posts.asStateFlow()

    override suspend fun searchUsers(query: String): List<User> = withContext(Dispatchers.Default) {
        val list = _users.value
        if (query.isBlank()) list
        else list.filter {
            it.name.contains(query, ignoreCase = true) ||
                    it.username.contains(query, ignoreCase = true) ||
                    it.location.contains(query, ignoreCase = true)
        }
    }

    override fun toggleFollow(userId: String) {
        _users.update { currentList ->
            currentList.map { user ->
                if (user.id == userId) {
                    val nextFollowing = !user.isFollowing
                    user.copy(
                        isFollowing = nextFollowing,
                        followersCount = if (nextFollowing) user.followersCount + 1 else (user.followersCount - 1).coerceAtLeast(0)
                    )
                } else user
            }
        }
    }

    override fun toggleLike(postId: String) {
        _posts.update { currentPosts ->
            currentPosts.map { post ->
                if (post.id == postId) {
                    val nextLiked = !post.isLiked
                    post.copy(
                        isLiked = nextLiked,
                        likesCount = if (nextLiked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                    )
                } else post
            }
        }
    }

    override fun addPost(post: CommunityPost) {
        _posts.update { listOf(post) + it }
    }

    companion object {
        val initialUsers = listOf(
            User("u1", "Carlos Muntanya", "carlos_tramuntana", "Guía titulado de montaña en Serra de Tramuntana | GR 221", "Sóller, Mallorca", 384, 120, 32, false),
            User("u2", "Marta Senderista", "marta_routes", "Trail running y senderismo técnico de fin de semana", "Palma, Mallorca", 215, 95, 18, true),
            User("u3", "Joan Balear", "joan_senderisme", "Buscando calas vírgenes, barrancos y cimas en las Islas Baleares", "Inca, Mallorca", 540, 310, 47, false),
            User("u4", "Elena Alpinista", "elena_trail", "Amante de la alta montaña, vivacs y crestas técnicas", "Pirineos", 890, 240, 61, false),
            User("u5", "Marc Excursionista", "marc_excursions", "Rutas familiares, fotografía de flora autóctona y fauna", "Valldemossa, Mallorca", 162, 140, 12, true)
        )

        val initialPosts = listOf(
            CommunityPost("p1", initialUsers[0], "Pujada al Puig Major i Penyals d'Albarca", "Escorca, Mallorca", 14.8, "4h 20m", 920, "2 horas", 48, true, 7),
            CommunityPost("p2", initialUsers[1], "Circular Castell d'Alaró per Orient", "Alaró, Mallorca", 8.6, "2h 45m", 480, "5 horas", 29, false, 3),
            CommunityPost("p3", initialUsers[2], "Torrent de Pareis amb vistes al mar", "Sa Calobra, Mallorca", 7.1, "3h 15m", 360, "1 día", 67, true, 12)
        )
    }
}

/**
 * Repositorio de sesión y autenticación de usuarios.
 */
interface AuthRepository {
    fun getCurrentUser(): Flow<User?>
    fun getRecordedActivities(): Flow<List<RecordedActivity>>
    suspend fun login(email: String, name: String? = null): User
    suspend fun logout()
    fun saveActivity(activity: RecordedActivity)
}

class DefaultAuthRepository : AuthRepository {
    private val _currentUser = MutableStateFlow<User?>(
        User(
            id = "u_me",
            name = "Edu Senderista",
            username = "eduruteta",
            bio = "Amante de la montaña y senderos técnicos de Baleares",
            location = "Mallorca, Illes Balears",
            followersCount = 124,
            followingCount = 86,
            routesCount = 8
        )
    )
    override fun getCurrentUser(): Flow<User?> = _currentUser.asStateFlow()

    private val _activities = MutableStateFlow(
        listOf(
            RecordedActivity("act_1", "Ruta dels Tossals Verds", "Ayer, 09:30", 11.2, 11400, 640),
            RecordedActivity("act_2", "Paseo Cala Major a Illetes", "Hace 3 días", 4.8, 4200, 95)
        )
    )
    override fun getRecordedActivities(): Flow<List<RecordedActivity>> = _activities.asStateFlow()

    override suspend fun login(email: String, name: String?): User = withContext(Dispatchers.IO) {
        val username = email.substringBefore("@").lowercase()
        val displayName = name ?: username.replaceFirstChar { it.uppercase() }
        val user = User(
            id = "u_${System.currentTimeMillis()}",
            name = displayName,
            username = username,
            bio = "Senderista en Ruteta",
            location = "España",
            followersCount = 0,
            followingCount = 0,
            routesCount = _activities.value.size
        )
        _currentUser.value = user
        user
    }

    override suspend fun logout() = withContext(Dispatchers.IO) {
        _currentUser.value = null
    }

    override fun saveActivity(activity: RecordedActivity) {
        _activities.update { listOf(activity) + it }
        _currentUser.update { it?.copy(routesCount = it.routesCount + 1) }
    }
}
