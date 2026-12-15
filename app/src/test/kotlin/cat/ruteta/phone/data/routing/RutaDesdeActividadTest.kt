package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.routes.toRouteDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RutaDesdeActividadTest {

    private fun recorrido(n: Int, metros: Double = 10.0, segundos: Long = 5, alt: Double? = 100.0) =
        (0 until n).map { i ->
            PuntoActividad(39.57 + i * metros / 111_320.0, 2.65, alt, 1_000_000L + i * segundos * 1000)
        }

    private fun convertir(
        puntos: List<PuntoActividad> = recorrido(100),
        tipo: RoutingProfile = RoutingProfile.FOOT_HIKING,
        dificultad: DificultadRuta = DificultadRuta.MODERADA,
        titulo: String = "Volta",
        publica: Boolean = false,
    ) = RutaDesdeActividad.convertir("abc", titulo, tipo, dificultad, puntos, ascentMeters = 120.0, publica = publica, ahora = 42L)

    @Test
    fun `la ruta local y la peticion comparten id, tipo y dificultad`() {
        val r = convertir(tipo = RoutingProfile.FOOT_HIKING, dificultad = DificultadRuta.DIFICIL)!!
        assertEquals("local_abc", r.ruta.id)
        assertEquals("abc", r.peticion.clientId)
        assertEquals("foot-hiking", r.peticion.profile)
        assertEquals("foot-hiking", r.ruta.profile)
        assertEquals("DIFICIL", r.peticion.difficulty)
        assertEquals("Difícil", r.ruta.difficulty)
        assertEquals(false, r.peticion.isPublic)
        assertEquals(42L, r.ruta.createdAt)
    }

    @Test
    fun `caminar se envia como foot-walking`() {
        assertEquals("foot-walking", convertir(tipo = RoutingProfile.FOOT_WALKING)!!.peticion.profile)
    }

    @Test
    fun `la ruta local se puede seguir con los mismos puntos que se suben`() {
        val r = convertir()!!
        val detalle = r.ruta.toRouteDetail()
        assertEquals(100, detalle.points.size)
        assertEquals(r.peticion.geometry.coordinates.first()[1], detalle.points.first().lat, 1e-9)
        assertEquals(r.peticion.geometry.coordinates.last()[0], detalle.points.last().lng, 1e-9)
    }

    @Test
    fun `como mucho 50 waypoints y 25000 puntos, con inicio y final`() {
        val puntos = recorrido(30_000, metros = 1.0, segundos = 1)
        val r = convertir(puntos)!!
        assertEquals(50, r.peticion.waypoints.size)
        assertEquals(25_000, r.peticion.geometry.coordinates.size)
        assertEquals(puntos.first().latitude, r.peticion.waypoints.first().latitude, 1e-9)
        assertEquals(puntos.last().latitude, r.peticion.waypoints.last().latitude, 1e-9)
    }

    @Test
    fun `el tiempo estimado es a pie (Naismith), no el de la actividad`() {
        // 5 km llanos = 1 h; 600 m de subida = 1 h más.
        assertEquals(3600L, RutaDesdeActividad.tiempoEstimado(5_000.0, 0.0))
        assertEquals(7200L, RutaDesdeActividad.tiempoEstimado(5_000.0, 600.0))
        val r = convertir()!!
        assertEquals(RutaDesdeActividad.tiempoEstimado(r.peticion.distanceMeters, 120.0), r.peticion.estimatedDurationSeconds)
        assertEquals(r.peticion.estimatedDurationSeconds, r.ruta.estimatedDurationSeconds)
    }

    @Test
    fun `sin recorrido no hay ruta y el titulo nunca queda vacio`() {
        assertNull(convertir(puntos = recorrido(1)))
        assertEquals("Ruta", convertir(titulo = "  ")!!.peticion.title)
        assertEquals(100, convertir(titulo = "x".repeat(150))!!.ruta.title.length)
    }

    @Test
    fun `por defecto es privada y del usuario, y el selector Visibilitat la publica`() {
        val privada = convertir()!!
        assertFalse(privada.peticion.isPublic)
        assertFalse(privada.ruta.isPublic)
        assertTrue(privada.ruta.isMine)

        val publica = convertir(publica = true)!!
        assertTrue(publica.peticion.isPublic)
        assertTrue(publica.ruta.isPublic)
        assertTrue(publica.ruta.isMine)
    }
}
