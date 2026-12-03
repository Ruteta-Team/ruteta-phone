package cat.ruteta.phone.auth

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cat.ruteta.phone.R
import cat.ruteta.phone.auth.GoogleAuthClient
import cat.ruteta.phone.auth.UsernameRules
import cat.ruteta.phone.data.UserProfile
import cat.ruteta.phone.data.UserRepository
import cat.ruteta.phone.data.LocalUserRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Cuenta de Google que ha iniciado el registro y aún necesita elegir nombre de usuario. */
    val pendingAccount: GoogleAccount? = null,
)

/** Eventos de un solo uso que la UI convierte en navegación. */
sealed interface AuthEvent {
    data object GoToUsername : AuthEvent
    data object GoToProfile : AuthEvent
}

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: UserRepository = LocalUserRepository(application)
    private val googleAuth = GoogleAuthClient(
        context = application,
        serverClientId = application.getString(R.string.google_web_client_id),
    )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _events = Channel<AuthEvent>(Channel.BUFFERED)
    val events: Flow<AuthEvent> = _events.receiveAsFlow()

    /** Recupera la sesión guardada. Devuelve `true` si hay un usuario con sesión iniciada. */
    suspend fun restoreSession(): Boolean {
        if (_currentUser.value == null) {
            _currentUser.value = repository.getSession()
        }
        return _currentUser.value != null
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * INICIAR SESIÓN: elige cuenta de Google y solo entra si ya está registrada.
     * Si no lo está, muestra un error.
     */
    fun login(activityContext: Context) = withGoogleAccount(activityContext) { account ->
        val user = repository.findByEmail(account.email)
        if (user == null) {
            fail("Esta cuenta de Google (${account.email}) aún no está registrada. Regístrate primero.")
        } else {
            startSession(user)
        }
    }

    /**
     * REGISTRO, paso 1: elige cuenta de Google. Si es nueva pasamos a pedir el nombre de
     * usuario; si ya estaba registrada, error.
     */
    fun register(activityContext: Context) = withGoogleAccount(activityContext) { account ->
        if (repository.findByEmail(account.email) != null) {
            fail("Esta cuenta de Google (${account.email}) ya está registrada. Inicia sesión.")
        } else {
            _uiState.update { it.copy(isLoading = false, pendingAccount = account) }
            _events.send(AuthEvent.GoToUsername)
        }
    }

    /** REGISTRO, paso 2: valida el nombre de usuario y crea la cuenta. */
    fun completeRegistration(rawUsername: String) {
        val account = _uiState.value.pendingAccount ?: return
        if (_uiState.value.isLoading) return

        val username = UsernameRules.sanitize(rawUsername.trim().removePrefix("@"))
        UsernameRules.validate(username)?.let { message ->
            _uiState.update { it.copy(error = message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            if (repository.isUsernameTaken(username)) {
                fail("Ese nombre de usuario ya está en uso. Prueba con otro.")
                return@launch
            }
            val user = UserProfile(name = account.name, username = username, email = account.email)
            repository.register(user)
            startSession(user)
        }
    }

    fun logout() {
        _currentUser.value = null
        _uiState.update { AuthUiState() }
        viewModelScope.launch {
            repository.clearSession()
            googleAuth.clearState()
        }
    }

    // ---------------------------------------------------------------------------------

    private fun withGoogleAccount(
        activityContext: Context,
        onAccount: suspend (GoogleAccount) -> Unit,
    ) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                when (val result = googleAuth.signIn(activityContext)) {
                    is GoogleAuthResult.Success -> onAccount(result.account)
                    GoogleAuthResult.Cancelled -> _uiState.update { it.copy(isLoading = false) }
                    is GoogleAuthResult.Failure -> fail(result.message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Que nunca se quede el estado en "cargando" ni se pierda el error.
                Log.e("AuthViewModel", "Fallo inesperado en login/registro", e)
                fail("Error inesperado: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private suspend fun startSession(user: UserProfile) {
        repository.saveSession(user.email)
        _currentUser.value = user
        _uiState.update { it.copy(isLoading = false, error = null) }
        _events.send(AuthEvent.GoToProfile)
    }

    private fun fail(message: String) {
        _uiState.update { it.copy(isLoading = false, error = message) }
    }
}
