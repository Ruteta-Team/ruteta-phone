package cat.ruteta.phone.data.routing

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
                    val errorMsg = when (response.code()) {
                        400, 404, 422 -> "No se encontró un camino peatonal válido entre los puntos."
                        429 -> "Límite de consultas de ruta alcanzado. Inténtalo en unos segundos."
                        502, 503, 504 -> "El servicio de rutas no está disponible temporalmente."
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
