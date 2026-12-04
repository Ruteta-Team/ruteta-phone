package cat.ruteta.phone.data.routing

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

interface RouteRepository {
    suspend fun previewRoute(request: RoutePreviewRequest): Result<RoutePreviewResponse>
}

class RoutePreviewException(message: String) : Exception(message)

class RemoteRouteRepository(
    private val apiService: RouteApiService = RouteNetworkClient.apiService,
) : RouteRepository {

    override suspend fun previewRoute(request: RoutePreviewRequest): Result<RoutePreviewResponse> =
        withContext(Dispatchers.IO) {
            try {
                val response = apiService.previewRoute(request)
                if (response.isSuccessful) {
                    val body = response.body()
                    val coords = body?.geometry?.coordinates.orEmpty()
                    if (body == null || coords.size < 2) {
                        Result.failure(
                            RoutePreviewException("El servidor devolvió una ruta vacía o incompleta."),
                        )
                    } else {
                        Result.success(body)
                    }
                } else {
                    val errorBodyText = response.errorBody()?.string()
                    val errorJson = errorBodyText?.let { texto ->
                        runCatching { JsonParser.parseString(texto).asJsonObject }.getOrNull()
                    }
                    val codigo = errorJson?.get("codigo")?.takeUnless { it.isJsonNull }?.asString

                    val errorMsg = when {
                        response.code() == 401 -> "Tu sesión ha caducado. Vuelve a iniciar sesión."
                        codigo == "RUTA_NO_ENCONTRADA" -> "No hay un camino a pie entre los puntos. Mueve los que estén lejos de un camino."
                        codigo == "RUTA_DEMASIADO_LARGA" -> "La ruta es demasiado larga. Acórtala."
                        response.code() == 429 -> "Demasiadas rutas seguidas. Espera unos segundos."
                        response.code() in 500..599 -> "El servicio de rutas no está disponible. Inténtalo más tarde."
                        else -> "Error al calcular la ruta (HTTP ${response.code()})."
                    }
                    Result.failure(RoutePreviewException(errorMsg))
                }
            } catch (_: SocketTimeoutException) {
                Result.failure(
                    RoutePreviewException("Tiempo de espera agotado al calcular la ruta."),
                )
            } catch (_: UnknownHostException) {
                Result.failure(
                    RoutePreviewException("Sin conexión con el servidor de rutas."),
                )
            } catch (_: IOException) {
                Result.failure(
                    RoutePreviewException("Error de red al conectar con el servicio de rutas."),
                )
            } catch (e: Exception) {
                Result.failure(
                    RoutePreviewException(e.message ?: "Error inesperado al calcular la ruta."),
                )
            }
        }
}
