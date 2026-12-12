package cat.ruteta.phone.routes.follow

import cat.ruteta.phone.routes.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos

class RouteProgressTrackerTest {

    // Origen en Palma. Las posiciones se dan en metros hacia el este y hacia el norte.
    private val origin = LatLng(39.5696, 2.6502)
    private val metersPerDegLat = 110_574.0
    private val metersPerDegLng = 111_320.0 * cos(Math.toRadians(origin.lat))

    private fun at(east: Double, north: Double = 0.0) =
        LatLng(origin.lat + north / metersPerDegLat, origin.lng + east / metersPerDegLng)

    /** Ruta recta de 1 km hacia el este, con un punto cada 100 m. */
    private val straight = (0..10).map { at(it * 100.0) }

    /** Cuadrado de 400 m de lado que empieza y acaba en el mismo punto. */
    private val loop = listOf(at(0.0), at(400.0), at(400.0, 400.0), at(0.0, 400.0), at(0.0))

    @Test
    fun lejos_de_la_ruta_se_acerca_al_punto_mas_cercano() {
        val tracker = RouteProgressTracker("r", straight)

        val state = tracker.update(at(500.0, 200.0))

        assertEquals(FollowPhase.APPROACHING, state.phase)
        assertEquals(200.0, state.distanceToRouteMeters, 2.0)
        assertNotNull(state.joinPoint)
        assertEquals(0.0, RouteGeo.distance(state.joinPoint!!, at(500.0)), 2.0)
        assertEquals(2, state.approach.size)
        assertEquals(straight, state.remaining) // todavía no se ha recorrido nada
    }

    @Test
    fun se_puede_entrar_por_la_mitad_y_lo_anterior_desaparece() {
        val tracker = RouteProgressTracker("r", straight)

        val state = tracker.update(at(450.0, 10.0))

        assertEquals(FollowPhase.ON_ROUTE, state.phase)
        assertEquals(550.0, state.remainingMeters, 3.0)
        assertTrue(state.approach.isEmpty())
        assertNull(state.joinPoint)
        assertEquals(0.0, RouteGeo.distance(state.remaining.first(), at(450.0)), 2.0)
        assertEquals(straight.last(), state.remaining.last())
    }

    @Test
    fun la_linea_se_acorta_al_avanzar_y_no_vuelve_atras() {
        val tracker = RouteProgressTracker("r", straight)
        tracker.update(at(0.0))

        val forward = tracker.update(at(300.0, 5.0))
        assertEquals(700.0, forward.remainingMeters, 3.0)

        // Salto del GPS hacia atrás: el avance se mantiene.
        val back = tracker.update(at(200.0, 5.0))
        assertEquals(700.0, back.remainingMeters, 3.0)
        assertEquals(FollowPhase.ON_ROUTE, back.phase)
    }

    @Test
    fun al_salirse_y_volver_hace_falta_acercarse_mas_que_para_salir() {
        val tracker = RouteProgressTracker("r", straight)
        tracker.update(at(200.0))

        assertEquals(FollowPhase.ON_ROUTE, tracker.update(at(250.0, 45.0)).phase) // dentro de 50 m
        val off = tracker.update(at(300.0, 80.0))
        assertEquals(FollowPhase.OFF_ROUTE, off.phase)
        assertEquals(0.0, RouteGeo.distance(off.joinPoint!!, at(300.0)), 2.0)
        assertEquals(750.0, off.remainingMeters, 3.0) // lo que faltaba antes de salirse

        assertEquals(FollowPhase.OFF_ROUTE, tracker.update(at(320.0, 40.0)).phase) // 40 m: aún fuera
        val back = tracker.update(at(340.0, 20.0))
        assertEquals(FollowPhase.ON_ROUTE, back.phase)
        assertEquals(660.0, back.remainingMeters, 3.0)
    }

    @Test
    fun en_una_ruta_circular_empezar_en_el_inicio_no_la_da_por_terminada() {
        val tracker = RouteProgressTracker("r", loop)

        val state = tracker.update(at(5.0, 5.0))

        assertEquals(FollowPhase.ON_ROUTE, state.phase)
        assertEquals(1600.0, state.remainingMeters, 15.0)
    }

    @Test
    fun en_una_ruta_circular_se_termina_al_volver_al_inicio() {
        val tracker = RouteProgressTracker("r", loop)
        tracker.update(at(0.0))
        tracker.update(at(400.0, 0.0))
        tracker.update(at(400.0, 400.0))
        tracker.update(at(0.0, 400.0))

        val state = tracker.update(at(0.0, 10.0))

        assertEquals(FollowPhase.FINISHED, state.phase)
        assertTrue(state.remaining.isEmpty())
    }

    @Test
    fun al_llegar_al_final_se_termina_y_ya_no_cambia() {
        val tracker = RouteProgressTracker("r", straight)
        tracker.update(at(900.0))

        val end = tracker.update(at(990.0))
        assertEquals(FollowPhase.FINISHED, end.phase)
        assertTrue(end.remaining.isEmpty())

        assertEquals(FollowPhase.FINISHED, tracker.update(at(500.0, 300.0)).phase)
    }
}
