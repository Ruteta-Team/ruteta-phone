package cat.ruteta.phone.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cat.ruteta.phone.data.activities.ProfileActivityRepository
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.fotos.Portadas
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ProfileActivitiesState {
    data object NotLoaded : ProfileActivitiesState
    data object Loading : ProfileActivitiesState
    /** An empty list means the user has no activities. */
    data class Loaded(val activities: List<RemoteActivitySummary>) : ProfileActivitiesState
    data class Error(val message: String) : ProfileActivitiesState
}

/** Skeleton: inject a real repository before connecting this to ProfileScreen. */
class ProfileActivitiesViewModel(
    private val repository: ProfileActivityRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<ProfileActivitiesState>(ProfileActivitiesState.NotLoaded)
    val state = _state.asStateFlow()
    private var loadJob: Job? = null

    fun loadActivities() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.value = ProfileActivitiesState.Loading
            try {
                val activities = repository.getActivities()
                // Si el servidor ya devuelve la portada de las actividades, se recuerda en el móvil.
                activities.forEach { Portadas.desdeServidor(PoiOwner.Activity(it.id), it.coverPhotoUrl) }
                _state.value = ProfileActivitiesState.Loaded(activities)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = ProfileActivitiesState.Error("No s'han pogut carregar les activitats.")
            }
        }
    }
}
