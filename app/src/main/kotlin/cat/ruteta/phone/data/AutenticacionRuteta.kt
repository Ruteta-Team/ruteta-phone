package cat.ruteta.phone.data

import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Añade el token de acceso de Ruteta a cada petición y, si la API responde 401, renueva la sesión
 * una sola vez y repite la petición. La renovación va bloqueada para toda la app: dos renovaciones a
 * la vez con el mismo token harían que la API cerrara todas las sesiones del usuario.
 */
class AutenticacionRuteta(
    private val sesion: SesionStore,
    private val api: RutetaApi = RutetaApi(),
) : Interceptor, Authenticator {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sesion.tokenAcceso() ?: return chain.proceed(chain.request())
        return chain.proceed(
            chain.request().newBuilder().header("Authorization", "Bearer $token").build(),
        )
    }

    /** OkHttp lo llama cuando la API responde 401. Devuelve la petición repetida o null para rendirse. */
    override fun authenticate(route: Route?, response: Response): Request? {
        // Ya se había repetido una vez: la sesión no es válida.
        if (response.priorResponse != null) return null

        synchronized(BLOQUEO) {
            val tokenEnviado = response.request.header("Authorization")?.removePrefix("Bearer ")
            val tokenActual = sesion.tokenAcceso()

            val token = if (tokenActual != null && tokenActual != tokenEnviado) {
                // Otra petición ya renovó mientras esta esperaba: se usa su token, sin renovar otra vez.
                tokenActual
            } else {
                val renovacion = sesion.tokenRenovacion() ?: return null
                when (val resultado = runBlocking { api.renovar(renovacion) }) {
                    is RutetaApi.Resultado.Correcto -> {
                        sesion.guardarTokens(resultado.valor)
                        resultado.valor.tokenAcceso
                    }
                    // 401 SESION_NO_VALIDA: hay que volver a iniciar sesión con Google.
                    is RutetaApi.Resultado.Error -> return null
                }
            }

            return response.request.newBuilder().header("Authorization", "Bearer $token").build()
        }
    }

    private companion object {
        /** Común a todas las instancias, para que nunca haya dos renovaciones a la vez. */
        val BLOQUEO = Any()
    }
}
