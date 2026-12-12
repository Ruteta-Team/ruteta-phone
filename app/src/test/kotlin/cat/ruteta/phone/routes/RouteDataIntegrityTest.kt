package cat.ruteta.phone.routes

import cat.ruteta.phone.ui.screens.UserRouteItem
import org.junit.Assert.*
import org.junit.Test

class RouteDataIntegrityTest {
    @Test fun persistenceKeepsExactMetricsDurationAndOriginalGeometry() {
        val entity = cat.ruteta.phone.data.SavedRouteEntity(
            id = "exact", title = "Ruta", geoJsonGeometry =
                """{"type":"Feature","geometry":{"type":"LineString","coordinates":[[2.6,39.5,80],[2.7,39.6,100]]}}""",
            distanceMeters = 512.375, ascentMeters = 20.75,
            estimatedDurationSeconds = 3671, profile = "foot-hiking",
            createdAt = 1234, updatedAt = 5678,
        )
        val detail = entity.toRouteDetail().copy(distance = "text localitzat", elevation = "—", duration = "1 h")
        assertEquals(entity, detail.toEntity())
    }

    @Test fun freshDetailRequiresNumericMetricsInsteadOfParsingLabels() {
        val detail = UserRouteItem("missing", "Ruta", "500 m", "+12,5 m", "1 h", "Fàcil").toDetail()
        assertThrows(IllegalArgumentException::class.java) { detail.toEntity() }
    }

    @Test fun missingTrackDoesNotCreateACircularRoute() {
        val detail = UserRouteItem("missing", "Sense traçat", "5 km", "100 m", "1 h", "Moderada").toDetail()
        assertTrue(detail.points.isEmpty())
        assertTrue(detail.elevationProfile.isEmpty())
        assertEquals("", detail.description)
    }

    @Test fun legacyElevationJsonIsNotUsedWithoutGeometryAltitudes() {
        val original = RouteDetail("legacy", "Ruta", "1 km", "100 m", "20 min", "Fàcil", "",
            listOf(LatLng(39.5, 2.6), LatLng(39.6, 2.7)), emptyList(),
            distanceMeters = 1000.0, ascentMeters = 100.0, estimatedDurationSeconds = 1200)
        val entity = original.toEntity().copy(elevationProfileJson = "[100,200,150]")
        assertTrue(entity.toRouteDetail().elevationProfile.isEmpty())
        assertEquals(original.points, entity.toRouteDetail().points)
    }

    @Test fun actualGeometryAltitudesSurviveRoundTrip() {
        val original = RouteDetail("real", "Ruta", "1 km", "20 m", "20 min", "Fàcil", "",
            listOf(LatLng(39.5, 2.6), LatLng(39.6, 2.7)), listOf(80f, 100f),
            distanceMeters = 1000.0, ascentMeters = 20.0, estimatedDurationSeconds = 1200)
        assertEquals(original.elevationProfile, original.toEntity().toRouteDetail().elevationProfile)
    }
}
