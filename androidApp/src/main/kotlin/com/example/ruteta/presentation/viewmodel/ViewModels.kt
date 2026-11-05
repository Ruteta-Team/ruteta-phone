package com.example.ruteta.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ruteta.data.location.DefaultLocationTracker
import com.example.ruteta.data.location.LocationTracker
import com.example.ruteta.data.repository.AuthRepository
import com.example.ruteta.data.repository.CommunityRepository
import com.example.ruteta.data.repository.RouteRepository
import com.example.ruteta.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// -------------------------------------------------------------------------
// TRACKING VIEWMODEL (MVI / UDF)
// -------------------------------------------------------------------------

data class TrackingUiState(
    val isTracking: Boolean = false,
    val isSimulation: Boolean = true,
    val points: List<GpsPoint> = emptyList(),
    val elapsedSeconds: Int = 0,
    val distanceKm: Double = 0.0,
    val currentAltitude: Double = 520.0,
    val elevationGainM: Int = 0,
    val currentPace: String = "--:--",
    val showSaveDialog: Boolean = false
)

class TrackingViewModel(
    private val locationTracker: LocationTracker,
    private val authRepository: AuthRepository,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrackingUiState())
    val uiState: StateFlow<TrackingUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        // Observa el flujo de GPS emitido por LocationTracker
        viewModelScope.launch {
            locationTracker.locationFlow
                .filterNotNull()
                .collect { newPoint ->
                    if (_uiState.value.isTracking) {
                        appendPoint(newPoint)
                    }
                }
        }
    }

    fun startTracking() {
        if (_uiState.value.isTracking) return

        _uiState.update { it.copy(isTracking = true) }
        locationTracker.startTracking(_uiState.value.isSimulation)

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { state ->
                    val nextSec = state.elapsedSeconds + 1
                    val pace = if (state.distanceKm > 0.05) {
                        val paceSec = (nextSec / state.distanceKm).toInt()
                        "%d:%02d".format(paceSec / 60, paceSec % 60)
                    } else "--:--"

                    state.copy(
                        elapsedSeconds = nextSec,
                        currentPace = pace
                    )
                }
            }
        }
    }

    fun stopTracking() {
        timerJob?.cancel()
        timerJob = null
        locationTracker.stopTracking()
        _uiState.update { it.copy(showSaveDialog = true) }
    }

    fun toggleSimulation() {
        _uiState.update { it.copy(isSimulation = !it.isSimulation) }
        if (_uiState.value.isTracking) {
            locationTracker.stopTracking()
            locationTracker.startTracking(_uiState.value.isSimulation)
        }
    }

    fun dismissSaveDialog() {
        _uiState.update { it.copy(showSaveDialog = false) }
        resetTracking()
    }

    fun confirmSaveActivity(title: String, author: User?) {
        val state = _uiState.value
        val activity = RecordedActivity(
            id = "act_${System.currentTimeMillis()}",
            title = title.ifBlank { "Ruta de montaña" },
            date = "Hoy",
            distanceKm = state.distanceKm,
            durationSeconds = state.elapsedSeconds,
            elevationGainM = state.elevationGainM,
            points = state.points
        )

        // 1. Persistir en el repositorio del usuario
        authRepository.saveActivity(activity)

        // 2. Publicar en el muro de la comunidad
        val post = CommunityPost(
            id = "post_${System.currentTimeMillis()}",
            user = author ?: User("u_me", "Edu Senderista", "eduruteta", "Aventurero", "Mallorca", 0, 0, 1),
            title = activity.title,
            location = "Mallorca, Illes Balears",
            distanceKm = activity.distanceKm,
            durationText = "%02d:%02d".format(activity.durationSeconds / 60, activity.durationSeconds % 60),
            elevationM = activity.elevationGainM,
            timeAgo = "unos segundos",
            likesCount = 0,
            isLiked = false
        )
        communityRepository.addPost(post)

        dismissSaveDialog()
    }

    private fun appendPoint(point: GpsPoint) {
        _uiState.update { state ->
            val prevPoint = state.points.lastOrNull()
            val addedDistance = if (prevPoint != null) {
                DefaultLocationTracker.calculateDistanceKm(prevPoint, point)
            } else 0.0

            val addedElevation = if (prevPoint != null && point.altitude > prevPoint.altitude) {
                (point.altitude - prevPoint.altitude).toInt()
            } else 0

            state.copy(
                points = state.points + point,
                distanceKm = state.distanceKm + addedDistance,
                currentAltitude = point.altitude,
                elevationGainM = state.elevationGainM + addedElevation
            )
        }
    }

    private fun resetTracking() {
        locationTracker.reset()
        _uiState.update {
            TrackingUiState(
                isTracking = false,
                isSimulation = it.isSimulation
            )
        }
    }
}

// -------------------------------------------------------------------------
// COMMUNITY VIEWMODEL
// -------------------------------------------------------------------------

data class CommunityUiState(
    val searchQuery: String = "",
    val selectedTab: Int = 0,
    val users: List<User> = emptyList(),
    val filteredUsers: List<User> = emptyList(),
    val posts: List<CommunityPost> = emptyList(),
    val inspectedUser: User? = null
)

class CommunityViewModel(
    private val repository: CommunityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommunityUiState())
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.getUsers(),
                _uiState.map { it.searchQuery }.distinctUntilChanged()
            ) { allUsers, query ->
                val filtered = if (query.isBlank()) allUsers
                else allUsers.filter {
                    it.name.contains(query, ignoreCase = true) ||
                            it.username.contains(query, ignoreCase = true) ||
                            it.location.contains(query, ignoreCase = true)
                }
                allUsers to filtered
            }.collect { (all, filtered) ->
                _uiState.update { it.copy(users = all, filteredUsers = filtered) }
            }
        }

        viewModelScope.launch {
            repository.getPosts().collect { postList ->
                _uiState.update { it.copy(posts = postList) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onTabSelected(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun onToggleFollow(userId: String) {
        repository.toggleFollow(userId)
    }

    fun onToggleLike(postId: String) {
        repository.toggleLike(postId)
    }

    fun onInspectUser(user: User?) {
        _uiState.update { it.copy(inspectedUser = user) }
    }
}

// -------------------------------------------------------------------------
// AUTH VIEWMODEL
// -------------------------------------------------------------------------

data class AuthUiState(
    val currentUser: User? = null,
    val recordedActivities: List<RecordedActivity> = emptyList(),
    val isAuthDialogOpen: Boolean = false,
    val isRegisterMode: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(
    private val repository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getCurrentUser().collect { user ->
                _uiState.update { it.copy(currentUser = user) }
            }
        }
        viewModelScope.launch {
            repository.getRecordedActivities().collect { acts ->
                _uiState.update { it.copy(recordedActivities = acts) }
            }
        }
    }

    fun openAuthDialog(registerMode: Boolean = false) {
        _uiState.update { it.copy(isAuthDialogOpen = true, isRegisterMode = registerMode, errorMessage = null) }
    }

    fun closeAuthDialog() {
        _uiState.update { it.copy(isAuthDialogOpen = false, errorMessage = null) }
    }

    fun login(email: String, name: String? = null) {
        viewModelScope.launch {
            try {
                repository.login(email, name)
                closeAuthDialog()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Error al autenticar") }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }
}

// -------------------------------------------------------------------------
// EXPLORE VIEWMODEL
// -------------------------------------------------------------------------

data class ExploreUiState(
    val searchQuery: String = "",
    val selectedFilter: String = "Todas",
    val routes: List<Route> = emptyList()
)

class ExploreViewModel(
    private val repository: RouteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getRoutes().collect { allRoutes ->
                _uiState.update { it.copy(routes = allRoutes) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        refreshFilter()
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter) }
        refreshFilter()
    }

    private fun refreshFilter() {
        viewModelScope.launch {
            val filtered = repository.filterRoutes(_uiState.value.searchQuery, _uiState.value.selectedFilter)
            _uiState.update { it.copy(routes = filtered) }
        }
    }
}
