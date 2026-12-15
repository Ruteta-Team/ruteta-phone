package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.SavedRouteEntity
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.toEntity
import cat.ruteta.phone.routes.toRouteDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedRouteRepositoryTest {

    @Test
    fun `convierte RouteDetail a SavedRouteEntity y viceversa sin perder datos`() {
        val originalDetail = RouteDetail(
            id = "test_route_1",
            distanceMeters = 8500.0,
            ascentMeters = 350.0,
            estimatedDurationSeconds = 8100L,
            title = "Ruta de prueba en Tramuntana",
            distance = "8.5 km",
            elevation = "350 m",
            duration = "2h 15m",
            difficulty = "Moderada",
            description = "Preciosa ruta por la Sierra de Tramuntana.",
            points = listOf(
                LatLng(39.7662, 2.7155),
                LatLng(39.7734, 2.7412),
                LatLng(39.7662, 2.7155)
            ),
            elevationProfile = listOf(100f, 350f, 100f)
        )

        val entity = originalDetail.toEntity(profile = "foot-hiking")

        assertEquals("test_route_1", entity.id)
        assertEquals("Ruta de prueba en Tramuntana", entity.title)
        assertEquals(8500.0, entity.distanceMeters, 0.01)
        assertEquals(350.0, entity.ascentMeters, 0.01)
        assertEquals("foot-hiking", entity.profile)
        assertEquals(8100L, entity.estimatedDurationSeconds)
        assertTrue(entity.geoJsonGeometry.contains("LineString"))

        val convertedDetail = entity.toRouteDetail()

        assertEquals(originalDetail.id, convertedDetail.id)
        assertEquals(originalDetail.title, convertedDetail.title)
        assertEquals(originalDetail.difficulty, convertedDetail.difficulty)
        assertEquals(originalDetail.description, convertedDetail.description)
        assertEquals(3, convertedDetail.points.size)
        assertEquals(39.7662, convertedDetail.points.first().lat, 0.0001)
        assertEquals(2.7155, convertedDetail.points.first().lng, 0.0001)
        assertEquals(originalDetail.elevationProfile, convertedDetail.elevationProfile)
    }

    @Test
    fun `maneja GeoJSON con formato estandar LineString correctamente`() {
        val geoJson = """
            {
              "type": "Feature",
              "geometry": {
                "type": "LineString",
                "coordinates": [
                  [2.6502, 39.5696],
                  [2.6194, 39.5637]
                ]
              }
            }
        """.trimIndent()

        val entity = SavedRouteEntity(
            id = "route_geojson_1",
            title = "Ruta Palma",
            geoJsonGeometry = geoJson,
            distanceMeters = 3200.0,
            ascentMeters = 50.0
        )

        val detail = entity.toRouteDetail()
        assertEquals("route_geojson_1", detail.id)
        assertEquals(2, detail.points.size)
        assertEquals(39.5696, detail.points[0].lat, 0.0001)
        assertEquals(2.6502, detail.points[0].lng, 0.0001)
        assertEquals(39.5637, detail.points[1].lat, 0.0001)
        assertEquals(2.6194, detail.points[1].lng, 0.0001)
    }

    @Test
    fun `una ruta nueva nace como privada (isPublic = false) y pasa a publica al actualizar su estado`() {
        val detail = RouteDetail(
            id = "test_private_1",
            distanceMeters = 5000.0,
            ascentMeters = 100.0,
            estimatedDurationSeconds = 3600L,
            title = "Ruta privada",
            distance = "5 km",
            elevation = "100 m",
            duration = "1h",
            difficulty = "Fácil",
            description = "Descripción",
            points = listOf(LatLng(39.5696, 2.6502), LatLng(39.5750, 2.6580)),
            elevationProfile = listOf(50f, 100f),
            isPublic = false
        )

        val entity = detail.toEntity()
        assertEquals(false, entity.isPublic)

        val updatedEntity = entity.copy(isPublic = true)
        assertEquals(true, updatedEntity.isPublic)

        val convertedDetail = updatedEntity.toRouteDetail()
        assertEquals(true, convertedDetail.isPublic)
    }
}
