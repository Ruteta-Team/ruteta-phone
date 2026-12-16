package cat.ruteta.phone.sync

import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.routing.DificultadRuta
import cat.ruteta.phone.data.routing.PendingRouteDao
import cat.ruteta.phone.data.routing.PendingRouteEntity
import cat.ruteta.phone.data.routing.RemoteSavedRoute
import cat.ruteta.phone.data.routing.RouteUploadRequest
import cat.ruteta.phone.data.routing.RoutingProfile
import cat.ruteta.phone.data.routing.RutaDesdeActividad
import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

private class FakePendingRouteDao : PendingRouteDao() {
    val rows = linkedMapOf<String, PendingRouteEntity>()
    override suspend fun insert(route: PendingRouteEntity) { rows[route.clientId] = route }
    override suspend fun getPending() = rows.values.filter { !it.failed }.sortedBy { it.createdAt }
    override suspend fun markAttempt(clientId: String, error: String?) {
        rows[clientId]?.let { rows[clientId] = it.copy(attempts = it.attempts + 1, lastError = error) }
    }
    override suspend fun markFailed(clientId: String, error: String?) {
        rows[clientId]?.let { rows[clientId] = it.copy(attempts = it.attempts + 1, lastError = error, failed = true) }
    }
    override suspend fun delete(clientId: String) { rows.remove(clientId) }
}

private class FakeSavedRouteDao : RutasGuardadas {
    val rows = linkedMapOf<String, SavedRouteEntity>()
    override suspend fun insertRoute(route: SavedRouteEntity) { rows[route.id] = route }
    override suspend fun getRoute(id: String) = rows[id]
    override suspend fun deleteRoute(id: String) { rows.remove(id) }
}

class RouteSyncQueueTest {
    private val pending = FakePendingRouteDao()
    private val saved = FakeSavedRouteDao()

    @Test
    fun `desa els errors de validacio i la traca sense copiar el cos`() = runTest {
        convertida()
        val json = """{"codigo":"TRAZADO_NO_VALIDO","traceId":"00-abc","errors":{"geometry.coordinates":["Invalid line"]},"token":"secret"}"""
        val queue = RouteSyncQueue(pending, saved, upload = {
            Response.error(400, json.toResponseBody("application/json".toMediaType()))
        })
        assertFalse(queue.uploadPending())
        val row = pending.rows.getValue("abc")
        assertTrue(row.failed)
        val reason = requireNotNull(row.lastError)
        listOf("HTTP 400", "TRAZADO_NO_VALIDO", "00-abc", "geometry.coordinates", "Invalid line")
            .forEach { assertTrue(reason.contains(it)) }
        assertFalse(reason.contains("secret"))
    }

    @Test
    fun `un error sense JSON conserva estat i reintent`() = runTest {
        convertida()
        val queue = RouteSyncQueue(pending, saved, upload = {
            Response.error(503, "<html>error</html>".toResponseBody("text/html".toMediaType()))
        })
        assertTrue(queue.uploadPending())
        assertEquals("HTTP 503", pending.rows.getValue("abc").lastError)
    }

    /** Deja en las dos tablas una ruta convertida, como hace RutaConvertidaRepository. */
    private suspend fun convertida(clientId: String = "abc"): RouteUploadRequest {
        val puntos = (0 until 10).map { PuntoActividad(39.57 + it * 0.0001, 2.65, 100.0, it * 5000L) }
        val r = RutaDesdeActividad.convertir(clientId, "Volta", RoutingProfile.FOOT_HIKING, DificultadRuta.MODERADA, puntos, 10.0)!!
        saved.insertRoute(r.ruta)
        pending.insert(PendingRouteEntity(clientId, r.ruta.id, Gson().toJson(r.peticion), createdAt = 1))
        return r.peticion
    }

    private fun remota(request: RouteUploadRequest, id: Long = 7) = RemoteSavedRoute(
        id = id, clientId = request.clientId, title = request.title, description = null,
        difficulty = request.difficulty, profile = request.profile, roundTrip = false,
        distanceMeters = request.distanceMeters, ascentMeters = request.ascentMeters,
        estimatedDurationSeconds = request.estimatedDurationSeconds, geometry = request.geometry,
        waypoints = request.waypoints, createdAt = "2026-12-12T19:00:00Z",
    )

    private fun error(code: Int): Response<RemoteSavedRoute> =
        Response.error(code, "{}".toResponseBody("application/json".toMediaType()))

    @Test
    fun `al subirla se sustituye la ruta local por la del servidor`() = runTest {
        convertida()
        var enviada: RouteUploadRequest? = null
        var sustituida: Pair<String, String>? = null
        val queue = RouteSyncQueue(pending, saved, upload = { req ->
            enviada = req
            Response.success(201, remota(req))
        }, alSustituir = { local, remote -> sustituida = local to remote })

        assertFalse(queue.uploadPending())
        assertEquals("abc", enviada?.clientId)
        assertEquals(listOf("remote_7"), saved.rows.keys.toList())
        assertTrue(pending.rows.isEmpty())
        assertEquals("local_abc" to "remote_7", sustituida)
    }

    @Test
    fun `sin conexion o con error del servidor se reintenta y la ruta local sigue`() = runTest {
        convertida()
        val sinRed = RouteSyncQueue(pending, saved, upload = { throw IOException("sin red") })
        assertTrue(sinRed.uploadPending())
        val servidor = RouteSyncQueue(pending, saved, upload = { error(503) })
        assertTrue(servidor.uploadPending())

        val fila = pending.rows.getValue("abc")
        assertEquals(2, fila.attempts)
        assertFalse(fila.failed)
        assertTrue("local_abc" in saved.rows)
    }

    @Test
    fun `un rechazo definitivo se marca como fallido y no se vuelve a intentar`() = runTest {
        convertida()
        var llamadas = 0
        val queue = RouteSyncQueue(pending, saved, upload = { llamadas++; error(400) })
        assertFalse(queue.uploadPending())
        assertFalse(queue.uploadPending())

        assertEquals(1, llamadas)
        assertTrue(pending.rows.getValue("abc").failed)
        // La ruta se puede seguir haciendo en el móvil.
        assertTrue("local_abc" in saved.rows)
    }

    @Test
    fun `si se borro la ruta local antes de subirla, no se sube`() = runTest {
        convertida()
        saved.deleteRoute("local_abc")
        var llamadas = 0
        val queue = RouteSyncQueue(pending, saved, upload = { req -> llamadas++; Response.success(remota(req)) })

        assertFalse(queue.uploadPending())
        assertEquals(0, llamadas)
        assertNull(pending.rows["abc"])
    }

    @Test
    fun `se sube con el nombre y la visibilidad que tiene ahora la ruta en el movil`() = runTest {
        convertida()
        // Antes de tener conexión, el usuario le cambia el nombre y la publica desde el ⋮.
        saved.insertRoute(saved.rows.getValue("local_abc").copy(title = "Volta al Puig", isPublic = true))
        var enviada: RouteUploadRequest? = null
        val queue = RouteSyncQueue(pending, saved, upload = { req -> enviada = req; Response.success(201, remota(req)) })

        assertFalse(queue.uploadPending())
        assertEquals("Volta al Puig", enviada?.title)
        assertEquals(true, enviada?.isPublic)
        assertEquals("abc", enviada?.clientId)
    }
}
