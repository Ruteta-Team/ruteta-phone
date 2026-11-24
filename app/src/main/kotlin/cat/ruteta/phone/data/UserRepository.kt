package cat.ruteta.phone.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/**
 * Almacén de usuarios y de la sesión actual.
 *
 * Todas las funciones son `suspend` a propósito: hoy la implementación es local
 * ([LocalUserRepository]), pero si mañana usas Firebase/Supabase/una API propia
 * solo tienes que crear otra implementación; la UI y el ViewModel no cambian.
 */
interface UserRepository {
    /** Devuelve el usuario registrado con ese correo, o `null` si no existe. */
    suspend fun findByEmail(email: String): UserProfile?

    /** `true` si ya hay un usuario con ese nombre de usuario (sin distinguir mayúsculas). */
    suspend fun isUsernameTaken(username: String): Boolean

    /** Guarda un usuario nuevo. */
    suspend fun register(user: UserProfile)

    /** Usuario con sesión iniciada, o `null`. */
    suspend fun getSession(): UserProfile?

    suspend fun saveSession(email: String)

    suspend fun clearSession()
}

/**
 * Implementación local con SharedPreferences.
 *
 * OJO: los usuarios solo existen en ESTE dispositivo. Una cuenta registrada aquí
 * no se reconocerá en otro móvil ni tras desinstalar la app. Para eso hace falta
 * un backend (ver README).
 */
class LocalUserRepository(context: Context) : UserRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun findByEmail(email: String): UserProfile? = withContext(Dispatchers.IO) {
        val key = email.trim().lowercase()
        readUsers().optJSONObject(key)?.toProfile(key)
    }

    override suspend fun isUsernameTaken(username: String): Boolean = withContext(Dispatchers.IO) {
        val users = readUsers()
        users.keys().asSequence().any { key ->
            users.optJSONObject(key)?.optString(FIELD_USERNAME).equals(username, ignoreCase = true)
        }
    }

    override suspend fun register(user: UserProfile) {
        withContext(Dispatchers.IO) {
            val key = user.email.trim().lowercase()
            val users = readUsers()
            users.put(
                key,
                JSONObject()
                    .put(FIELD_NAME, user.name)
                    .put(FIELD_USERNAME, user.username),
            )
            prefs.edit().putString(KEY_USERS, users.toString()).commit()
        }
    }

    override suspend fun getSession(): UserProfile? = withContext(Dispatchers.IO) {
        val email = prefs.getString(KEY_SESSION, null) ?: return@withContext null
        readUsers().optJSONObject(email)?.toProfile(email)
    }

    override suspend fun saveSession(email: String) {
        withContext(Dispatchers.IO) {
            prefs.edit().putString(KEY_SESSION, email.trim().lowercase()).commit()
        }
    }

    override suspend fun clearSession() {
        withContext(Dispatchers.IO) {
            prefs.edit().remove(KEY_SESSION).commit()
        }
    }

    private fun readUsers(): JSONObject = try {
        JSONObject(prefs.getString(KEY_USERS, null) ?: "{}")
    } catch (ignored: JSONException) {
        JSONObject()
    }

    private fun JSONObject.toProfile(email: String) = UserProfile(
        name = optString(FIELD_NAME),
        username = optString(FIELD_USERNAME),
        email = email,
    )

    private companion object {
        const val PREFS_NAME = "ruteta_auth"
        const val KEY_USERS = "users"
        const val KEY_SESSION = "session_email"
        const val FIELD_NAME = "name"
        const val FIELD_USERNAME = "username"
    }
}
