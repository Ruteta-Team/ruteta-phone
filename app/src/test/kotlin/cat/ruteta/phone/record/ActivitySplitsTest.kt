package cat.ruteta.phone.record

import cat.ruteta.phone.data.activities.PuntoActividad
import org.junit.Assert.*
import org.junit.Test

class ActivitySplitsTest {
    private fun point(meters: Double, seconds: Long, segment: Int = 0) =
        PuntoActividad(Math.toDegrees(meters / 6_371_000.0), 2.0, null, seconds * 1000, segment)

    @Test fun interpolatesKilometersAndFinalPartial() {
        val splits = activitySplits(listOf(point(0.0, 0), point(2500.0, 750)))
        assertEquals(3, splits.size)
        assertTrue(splits.all { it.pace == splits.first().pace })
        assertTrue(splits.all { it.fraction == 1f })
    }

    @Test fun excludesPauseTimeAndDistanceBetweenSegments() {
        val continuous = activitySplits(listOf(point(0.0, 0), point(1200.0, 360)))
        val paused = activitySplits(listOf(
            point(0.0, 0), point(600.0, 180),
            point(2000.0, 1000, 1), point(2600.0, 1180, 1),
        ))
        assertEquals(continuous.size, paused.size)
        continuous.zip(paused).forEach { (a, b) ->
            assertEquals(a.pace, b.pace)
            assertEquals(a.fraction, b.fraction, 0.0001f)
        }
    }

    @Test fun stationaryTimeWithinSegmentCounts() {
        val splits = activitySplits(listOf(point(0.0, 0), point(0.0, 60), point(500.0, 210)))
        val reference = activitySplits(listOf(point(0.0, 0), point(500.0, 210)))
        assertEquals(reference, splits)
    }

    @Test fun absentOrInvalidGpsDoesNotInventSplits() {
        assertTrue(activitySplits(emptyList()).isEmpty())
        assertTrue(activitySplits(listOf(point(0.0, 0))).isEmpty())
        assertTrue(activitySplits(listOf(point(0.0, 10), point(500.0, 0))).isEmpty())
        assertTrue(activitySplits(listOf(point(0.0, 0), point(10000.0, 1))).isEmpty())
    }
}
