package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.activities.PuntoActividad
import cat.ruteta.phone.data.activities.RecorridoActividad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActividadComoRutaTest {

    /** Recorrido en línea recta hacia el norte: un punto cada [segundos] s y ~[metros] m. */
    private fun recorrido(n: Int, metros: Double = 10.0, segundos: Long = 5, alt: Double? = 100.0) =
        (0 until n).map { i ->
            PuntoActividad(
                latitude = 39.57 + i * metros / 111_320.0,
                longitude = 2.65,
                altitude = alt,
                time = 1_000_000L + i * segundos * 1000,
            )
        }

    @Test
    fun `la peticion lleva el trazado completo, perfil a pie y el id de la actividad como clientId`() {
        val puntos = recorrido(100)
        val peticion = ActividadComoRuta.peticion("6f1c2d3e-4b5a-4c7d-9e8f-0a1b2c3d4e5f", "Volta", puntos, 12.0, 600)

        assertNotNull(peticion)
        peticion!!
        assertEquals("6f1c2d3e-4b5a-4c7d-9e8f-0a1b2c3d4e5f", peticion.clientId)
        assertEquals("foot-walking", peticion.profile)
        assertEquals("LineString", peticion.geometry.type)
        assertEquals(100, peticion.geometry.coordinates.size)
        // [longitud, latitud, altitud]
        assertEquals(listOf(2.65, 39.57, 100.0), peticion.geometry.coordinates.first())
        assertEquals(12.0, peticion.ascentMeters, 0.0)
        assertEquals(600L, peticion.estimatedDurationSeconds)
        // 99 tramos de ~10 m
        assertEquals(990.0, peticion.distanceMeters, 5.0)
    }

    @Test
    fun `como mucho 50 waypoints, con el inicio y el final`() {
        val puntos = recorrido(1_000)
        val peticion = ActividadComoRuta.peticion("id", "Volta", puntos, 0.0, 0)!!

        assertEquals(50, peticion.waypoints.size)
        assertEquals(puntos.first().latitude, peticion.waypoints.first().latitude, 1e-9)
        assertEquals(puntos.last().latitude, peticion.waypoints.last().latitude, 1e-9)
    }

    @Test
    fun `un recorrido corto usa todos sus puntos como waypoints`() {
        val peticion = ActividadComoRuta.peticion("id", "Volta", recorrido(3), 0.0, 0)!!
        assertEquals(3, peticion.waypoints.size)
    }

    @Test
    fun `mas de 25000 puntos se aligeran sin perder el inicio ni el final`() {
        val puntos = recorrido(30_000, metros = 1.0, segundos = 1)
        val peticion = ActividadComoRuta.peticion("id", "Llarga", puntos, 0.0, 0)!!

        assertEquals(RecorridoActividad.MAX_PUNTOS, peticion.geometry.coordinates.size)
        assertEquals(puntos.first().latitude, peticion.geometry.coordinates.first()[1], 1e-9)
        assertEquals(puntos.last().latitude, peticion.geometry.coordinates.last()[1], 1e-9)
    }

    @Test
    fun `sin altitud o con altitud fuera de rango se envia solo longitud y latitud`() {
        val puntos = recorrido(2, alt = null) + recorrido(3, alt = 12_000.0).drop(2)
        val peticion = ActividadComoRuta.peticion("id", "Volta", puntos, 0.0, 0)!!
        assertTrue(peticion.geometry.coordinates.all { it.size == 2 })
    }

    @Test
    fun `sin dos puntos distintos no hay ruta`() {
        val unico = recorrido(1)
        assertNull(ActividadComoRuta.peticion("id", "Volta", unico + unico, 0.0, 0))
        assertNull(ActividadComoRuta.peticion("id", "Volta", emptyList(), 0.0, 0))
    }

    @Test
    fun `el titulo se recorta a 100 caracteres y nunca queda vacio`() {
        assertEquals(100, ActividadComoRuta.peticion("id", "x".repeat(150), recorrido(2), 0.0, 0)!!.title.length)
        assertEquals("Ruta", ActividadComoRuta.peticion("id", "   ", recorrido(2), 0.0, 0)!!.title)
    }

    @Test
    fun `privada por defecto y publica si se pide`() {
        assertEquals(false, ActividadComoRuta.peticion("id", "Volta", recorrido(2), 0.0, 0)!!.isPublic)
        assertEquals(true, ActividadComoRuta.peticion("id", "Volta", recorrido(2), 0.0, 0, publica = true)!!.isPublic)
    }
}
