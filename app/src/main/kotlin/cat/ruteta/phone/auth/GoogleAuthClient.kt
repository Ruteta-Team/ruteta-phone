package cat.ruteta.phone.auth

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlin.coroutines.cancellation.CancellationException

/** Datos de la cuenta de Google con la que el usuario ha iniciado sesión. */
data class GoogleAccount(
    val email: String,
    val name: String,
    /** Token de Google que se envía a la API de Ruteta para entrar o registrarse. Caduca a la hora. */
    val idToken: String,
)

sealed interface GoogleAuthResult {
    data class Success(val account: GoogleAccount) : GoogleAuthResult

    /** El usuario cerró el selector de cuentas. No es un error. */
    data object Cancelled : GoogleAuthResult

    data class Failure(val message: String) : GoogleAuthResult
}

/**
 * Envuelve CredentialManager + "Iniciar sesión con Google".
 *
 * Usamos [GetSignInWithGoogleOption] (el flujo del botón "Sign in with Google") tanto
 * para entrar como para registrarse: muestra TODAS las cuentas del dispositivo y
 * permite añadir una nueva. Si usáramos GetGoogleIdOption con
 * `filterByAuthorizedAccounts = true`, solo saldrían cuentas ya usadas en la app y
 * no se podría registrar a nadie nuevo.
 *
 * Quién está "registrado" y quién no lo decide la API de Ruteta
 * ([cat.ruteta.phone.data.RutetaApi]), no Google.
 */
class GoogleAuthClient(
    context: Context,
    private val serverClientId: String,
) {
    private val credentialManager = CredentialManager.create(context.applicationContext)

    /** En builds de depuración enseñamos el detalle técnico del error para poder diagnosticarlo. */
    private val debuggable =
        (context.applicationContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** @param activityContext debe ser una Activity: CredentialManager muestra su UI sobre ella. */
    suspend fun signIn(activityContext: Context): GoogleAuthResult {
        val clientId = serverClientId.trim()
        if (clientId.isBlank() || clientId.startsWith(PLACEHOLDER_PREFIX)) {
            return GoogleAuthResult.Failure(
                "Falta configurar google_web_client_id en strings.xml (mira el README).",
            )
        }

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()

        return try {
            val response = credentialManager.getCredential(activityContext, request)
            toAccount(response.credential)
        } catch (e: GetCredentialCancellationException) {
            // OJO: CredentialManager también devuelve "cancelado" cuando la configuración de Google
            // es incorrecta (SHA-1, ID de cliente, usuario de prueba...). Antes se ignoraba en
            // silencio y por eso no salía ningún mensaje.
            Log.w(TAG, "CredentialManager devolvió CANCELLED: ${e.message}", e)
            if (debuggable) {
                GoogleAuthResult.Failure(
                    "Google cerró el selector sin devolver cuenta (${e.message}). " +
                        "Si no lo has cancelado tú, revisa SHA-1, ID de cliente web y usuarios de prueba.",
                )
            } else {
                GoogleAuthResult.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No hay cuentas de Google disponibles", e)
            GoogleAuthResult.Failure(
                "No hay ninguna cuenta de Google disponible en este dispositivo." + detail(e),
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Error en CredentialManager: ${e.type}", e)
            GoogleAuthResult.Failure("No se pudo conectar con Google. Inténtalo de nuevo." + detail(e))
        } catch (e: CancellationException) {
            throw e // la corrutina se canceló: no es un error de Google
        } catch (e: Exception) {
            Log.e(TAG, "Error inesperado en el inicio de sesión", e)
            GoogleAuthResult.Failure("Error inesperado: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun detail(e: GetCredentialException): String =
        if (debuggable) " [${e.type}] ${e.message}" else ""

    /** Olvida la cuenta elegida, para que al volver a entrar se muestre de nuevo el selector. */
    suspend fun clearState() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "No se pudo limpiar el estado de credenciales", e)
        }
    }

    private fun toAccount(credential: Credential): GoogleAuthResult {
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleAuthResult.Failure("Tipo de credencial no soportado.")
        }

        return try {
            val google = GoogleIdTokenCredential.createFrom(credential.data)
            val email = google.id.trim().lowercase()

            // El nombre sale de la cuenta de Google; si no lo tiene, probamos nombre + apellidos
            // y, como último recurso, la parte local del correo.
            val name = google.displayName?.trim().takeUnless { it.isNullOrBlank() }
                ?: listOfNotNull(google.givenName, google.familyName).joinToString(" ").trim()
                    .ifBlank { email.substringBefore('@') }

            GoogleAuthResult.Success(GoogleAccount(email = email, name = name, idToken = google.idToken))
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Token de Google inválido", e)
            GoogleAuthResult.Failure("No se pudo leer la respuesta de Google.")
        }
    }

    private companion object {
        const val TAG = "GoogleAuthClient"
        const val PLACEHOLDER_PREFIX = "TU_WEB_CLIENT_ID"
    }
}
