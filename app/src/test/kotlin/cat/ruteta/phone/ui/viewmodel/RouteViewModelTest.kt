package cat.ruteta.phone.ui.viewmodel

import cat.ruteta.phone.data.routing.GeoJsonGeometryDto
import cat.ruteta.phone.data.routing.RoutePreviewException
import cat.ruteta.phone.data.routing.RoutePreviewRequest
import cat.ruteta.phone.data.routing.RoutePreviewResponse
import cat.ruteta.phone.data.routing.RouteRepository
import cat.ruteta.phone.data.routing.RoutingProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RouteViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `un solo waypoint no llama al servicio y mantiene geometria y metricas vacias`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository()
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.5696, 2.6502)
        advanceUntilIdle()

        assertEquals(1, viewModel.waypoints.value.size)
        assertEquals(0, fakeRepo.requests.size)
        assertNull(viewModel.routeGeoJson.value)
        assertNull(viewModel.metrics.value)
    }

    @Test
    fun `dos waypoints calculan la ruta con perfil foot-walking y actualizan metricas`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository()
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.5696, 2.6502)
        viewModel.addWaypoint(39.5637, 2.6194)
        advanceUntilIdle()

        assertEquals(1, fakeRepo.requests.size)
        val req = fakeRepo.requests.last()
        assertEquals("foot-walking", req.profile)
        assertFalse(req.roundTrip)
        assertEquals(2, req.waypoints.size)

        assertNotNull(viewModel.routeGeoJson.value)
        assertEquals(3250.0, viewModel.metrics.value?.distanceMeters ?: 0.0, 0.01)
        assertEquals(95.0, viewModel.metrics.value?.ascentMeters ?: 0.0, 0.01)
        assertEquals(2400L, viewModel.metrics.value?.estimatedDurationSeconds)
        assertEquals("openrouteservice", viewModel.metrics.value?.provider)
        assertNull(viewModel.errorMessage.value)
    }

    @Test
    fun `mover o quitar waypoints recalcula o limpia cuando quedan menos de dos puntos`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository()
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.5696, 2.6502)
        viewModel.addWaypoint(39.5750, 2.6550)
        viewModel.addWaypoint(39.5637, 2.6194)
        advanceUntilIdle()
        assertEquals(1, fakeRepo.requests.size)

        // Mover segundo punto
        viewModel.updateWaypoint(1, 39.5800, 2.6600)
        advanceUntilIdle()
        assertEquals(2, fakeRepo.requests.size)
        assertEquals(39.5800, fakeRepo.requests.last().waypoints[1].latitude, 0.0001)

        // Quitar punto intermedio (quedan 2 -> recalcula)
        viewModel.removeWaypoint(1)
        advanceUntilIdle()
        assertEquals(3, fakeRepo.requests.size)
        assertEquals(2, viewModel.waypoints.value.size)

        // Quitar ultimo punto (queda 1 -> limpia trazado y metricas sin llamar al backend)
        viewModel.removeLastWaypoint()
        advanceUntilIdle()
        assertEquals(3, fakeRepo.requests.size)
        assertEquals(1, viewModel.waypoints.value.size)
        assertNull(viewModel.routeGeoJson.value)
        assertNull(viewModel.metrics.value)
    }

    @Test
    fun `cambiar perfil a senderismo y activar roundTrip envia flags actualizados`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository()
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.7662, 2.7155)
        viewModel.addWaypoint(39.7734, 2.7412)
        advanceUntilIdle()

        viewModel.setProfile(RoutingProfile.FOOT_HIKING)
        advanceUntilIdle()
        assertEquals("foot-hiking", fakeRepo.requests.last().profile)
        assertFalse(fakeRepo.requests.last().roundTrip)

        viewModel.toggleRoundTrip()
        advanceUntilIdle()
        assertTrue(viewModel.roundTrip.value)
        assertTrue(fakeRepo.requests.last().roundTrip)
    }

    @Test
    fun `error recuperable conserva waypoints, no guarda ruta incompleta y permite reintentar`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository().apply {
            nextError = RoutePreviewException("No se encontró un camino peatonal válido entre los puntos.")
        }
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.5696, 2.6502)
        viewModel.addWaypoint(39.5000, 2.5000)
        advanceUntilIdle()

        assertEquals(2, viewModel.waypoints.value.size)
        assertNull(viewModel.routeGeoJson.value)
        assertNull(viewModel.metrics.value)
        assertFalse(viewModel.isLoading.value)
        assertEquals(
            "No se encontró un camino peatonal válido entre los puntos.",
            viewModel.errorMessage.value,
        )

        // Recuperar simulando que vuelve el camino/conexión y reintentar
        fakeRepo.nextError = null
        viewModel.requestRoutePreview()
        advanceUntilIdle()

        assertNull(viewModel.errorMessage.value)
        assertNotNull(viewModel.routeGeoJson.value)
        assertNotNull(viewModel.metrics.value)
    }

    @Test
    fun `clearRoute reinicia waypoints, geometria, metricas y errores`() = runTest(testDispatcher) {
        val fakeRepo = FakeRouteRepository()
        val viewModel = RouteViewModel(fakeRepo)

        viewModel.addWaypoint(39.5696, 2.6502)
        viewModel.addWaypoint(39.5637, 2.6194)
        advanceUntilIdle()

        viewModel.clearRoute()

        assertTrue(viewModel.waypoints.value.isEmpty())
        assertNull(viewModel.routeGeoJson.value)
        assertNull(viewModel.metrics.value)
        assertFalse(viewModel.isLoading.value)
        assertNull(viewModel.errorMessage.value)
    }

    private class FakeRouteRepository : RouteRepository {
        val requests = mutableListOf<RoutePreviewRequest>()
        var nextError: Throwable? = null

        override suspend fun previewRoute(request: RoutePreviewRequest): Result<RoutePreviewResponse> {
            requests.add(request)
            nextError?.let { return Result.failure(it) }

            val coords = request.waypoints.map { listOf(it.longitude, it.latitude) }
            return Result.success(
                RoutePreviewResponse(
                    type = "Feature",
                    geometry = GeoJsonGeometryDto(
                        type = "LineString",
                        coordinates = coords,
                    ),
                    distanceMeters = 3250.0,
                    ascentMeters = 95.0,
                    estimatedDurationSeconds = 2400L,
                    provider = "openrouteservice",
                ),
            )
        }
    }
}
