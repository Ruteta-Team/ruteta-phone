package cat.ruteta.desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class UserProfile(
    val name: String,
    val username: String,
    val email: String,
)

/**
 * Gestor singleton en memoria para el estado de autenticación de Ruteta.
 */
object AuthData {
    var currentUser by mutableStateOf<UserProfile?>(null)

    fun login(email: String, username: String = "ruteta") {
        val formattedName = email.substringBefore("@").replaceFirstChar { it.uppercase() }
        val cleanUsername = username.removePrefix("@").ifBlank { "ruteta" }

        currentUser = UserProfile(
            name = if ((cleanUsername == "ruteta") && (email == "ruteta@example.com")) "Ruteta User" else formattedName,
            username = "@$cleanUsername",
            email = email,
        )
    }

    fun logout() {
        currentUser = null
    }
}
