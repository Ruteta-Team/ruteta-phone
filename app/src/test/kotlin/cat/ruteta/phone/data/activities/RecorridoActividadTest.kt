package cat.ruteta.phone.data.activities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorridoActividadTest {

    /** Recorrido en línea recta hacia el norte: un punto cada [segundos] s y ~[metros] m. */
    private fun recorrido(n: Int, metros: Double = 10.0, segundos: Long = 5) =
        (0 until n).map { i ->
            PuntoActividad(
                latitude = 39.57 + i * metros / 111_320.0,
                longitude = 2.65,
                altitude = 100.0,
                time = 1_000_000L + i * segundos * 1000,
            )
        }

    @Test
    fun `se descartan los saltos del GPS, los repetidos y las coordenadas imposibles`() {
        val buenos = recorrido(5)
        val salto = buenos[2].copy(latitude = buenos[2].latitude + 0.05, time = buenos[2].time + 1) // ~5,5 km en 1 ms
        val repetido = buenos[3].copy(time = buenos[3].time + 1)
        val cero = PuntoActividad(0.0, 0.0, null, buenos[3].time + 2)
        val puntos = listOf(buenos[0], buenos[1], salto, buenos[2], buenos[3], repetido, cero, buenos[4])

        assertEquals(buenos, RecorridoActividad.limpiar(puntos))
    }

    @Test
    fun `sin hora fiable solo se descartan los saltos grandes`() {
        val a = PuntoActividad(39.57, 2.65, null, 0)
        val cerca = PuntoActividad(39.571, 2.65, null, 0) // ~110 m
        val lejos = PuntoActividad(39.60, 2.65, null, 0) // ~3 km
        assertEquals(listOf(a, cerca), RecorridoActividad.limpiar(listOf(a, cerca, lejos)))
    }

    @Test
    fun `repartir mantiene el orden y los extremos`() {
        val lista = (0..99).toList()
        val elegidos = RecorridoActividad.repartir(lista, 10)
        assertEquals(10, elegidos.size)
        assertEquals(0, elegidos.first())
        assertEquals(99, elegidos.last())
        assertEquals(elegidos.sorted(), elegidos)
        // Si ya cabe, no se toca.
        assertEquals(lista, RecorridoActividad.repartir(lista, 200))
    }

    @Test
    fun `los puntos para seguir no pasan de 25000 y conservan inicio y final`() {
        val puntos = recorrido(30_000, metros = 1.0, segundos = 1)
        val seguir = RecorridoActividad.puntosParaSeguir(puntos)
        assertEquals(RecorridoActividad.MAX_PUNTOS, seguir.size)
        assertEquals(puntos.first().latitude, seguir.first().lat, 1e-9)
        assertEquals(puntos.last().latitude, seguir.last().lat, 1e-9)
    }

    @Test
    fun `la distancia suma los tramos`() {
        // 99 tramos de ~10 m
        assertEquals(990.0, RecorridoActividad.distancia(recorrido(100)), 5.0)
        assertTrue(RecorridoActividad.distancia(recorrido(1)) == 0.0)
    }
}
