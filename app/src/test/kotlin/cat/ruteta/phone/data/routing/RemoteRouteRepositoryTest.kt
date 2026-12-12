package cat.ruteta.phone.data.routing

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * RouteApiService con los métodos que estos tests no usan. Así cada test solo
 * implementa previewRoute aunque la interfaz crezca.
 */
private abstract class FakeRouteApiService : RouteApiService {
    override suspend fun uploadRoute(request: RouteUploadRequest): Response<RemoteSavedRoute> =
        error("No se usa en estos tests")

    override suspend fun getRoutes(): Response<List<RemoteSavedRoute>> =
        error("No se usa en estos tests")

    override suspend fun getRoute(id: Long): Response<RemoteSavedRoute> =
        error("No se usa en estos tests")
}

class RemoteRouteRepositoryTest {

    private open class FakeRouteApiService : RouteApiService {
        override suspend fun visibility(id: Long, request: RouteVisibilityRequest): Response<RemoteSavedRoute> = error("Not used by routing tests")
        override suspend fun uploadRoute(request: RouteUploadRequest): Response<RemoteSavedRoute> = TODO()
        override suspend fun getRoutes(): Response<List<RemoteSavedRoute>> = TODO()
        override suspend fun getRoute(id: Long): Response<RemoteSavedRoute> = TODO()
        override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> = TODO()
    }

    private val sampleRequest = RoutePreviewRequest(
        profile = "foot-walking",
        waypoints = listOf(
            WaypointDto(39.5696, 2.6502),
            WaypointDto(39.5637, 2.6194),
        ),
        roundTrip = false,
    )

    @Test
    fun `devuelve exito cuando la geometria LineString es valida`() = runTest {
        val repo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    return Response.success(
                        RoutePreviewResponse(
                            geometry = GeoJsonGeometryDto(
                                coordinates = listOf(listOf(2.6502, 39.5696), listOf(2.6194, 39.5637)),
                            ),
                            distanceMeters = 3100.0,
                            ascentMeters = 80.0,
                            estimatedDurationSeconds = 2200L,
                            provider = "openrouteservice",
                        ),
                    )
                }
            },
        )

        val result = repo.previewRoute(sampleRequest)
        assertTrue(result.isSuccess)
        assertEquals(3100.0, result.getOrThrow().distanceMeters, 0.01)
    }

    @Test
    fun `devuelve error recuperable ante HTTP 422 cuando no hay camino peatonal`() = runTest {
        val repo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    return Response.error(
                        422,
                        "{\"codigo\":\"RUTA_NO_ENCONTRADA\"}".toResponseBody("application/json".toMediaType()),
                    )
                }
            },
        )

        val result = repo.previewRoute(sampleRequest)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("camino") == true)
    }

    @Test
    fun `devuelve error recuperable ante HTTP 503 cuando el proveedor no esta disponible`() = runTest {
        val repo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    return Response.error(
                        503,
                        "unavailable".toResponseBody("text/plain".toMediaType()),
                    )
                }
            },
        )

        val result = repo.previewRoute(sampleRequest)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("no está disponible") == true)
    }

    @Test
    fun `devuelve error recuperable si la geometria viene vacia o incompleta`() = runTest {
        val repo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    return Response.success(
                        RoutePreviewResponse(
                            geometry = GeoJsonGeometryDto(coordinates = listOf(listOf(2.6502, 39.5696))),
                        ),
                    )
                }
            },
        )

        val result = repo.previewRoute(sampleRequest)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("incompleta") == true)
    }

    @Test
    fun `maneja fallos de red y timeout como errores recuperables`() = runTest {
        val offlineRepo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    throw UnknownHostException("offline")
                }
            },
        )
        val timeoutRepo = RemoteRouteRepository(
            object : FakeRouteApiService() {
                override suspend fun previewRoute(request: RoutePreviewRequest): Response<RoutePreviewResponse> {
                    throw SocketTimeoutException("timeout")
                }
            },
        )

        assertTrue(offlineRepo.previewRoute(sampleRequest).exceptionOrNull()?.message?.contains("Sin conexión") == true)
        assertTrue(timeoutRepo.previewRoute(sampleRequest).exceptionOrNull()?.message?.contains("Tiempo de espera") == true)
    }
}
