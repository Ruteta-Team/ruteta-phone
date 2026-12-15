package cat.ruteta.phone.data.places

import com.google.gson.Gson
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PlaceCatalogTest {
    private fun catalog(): PlaceCatalog {
        val file = listOf(File("src/main/assets/places/mallorca.json"), File("app/src/main/assets/places/mallorca.json")).first { it.exists() }
        return file.reader().use { Gson().fromJson(it, PlaceCatalog::class.java).validate() }
    }

    @Test fun bundledCatalogHasAllMunicipalitiesAndValidLinks() {
        val catalog = catalog()
        assertEquals(53, catalog.places.count { it.type == "MUNICIPALITY" })
        assertEquals(250, catalog.places.count { it.type == "SETTLEMENT" })
        assertTrue(catalog.places.all { it.latitude in 39.0..40.0 && it.longitude in 2.0..3.6 })
    }

    @Test fun accentsAliasesAndWhitespaceFindPlaces() {
        val catalog = catalog()
        assertEquals("Sóller", catalog.search("  SOLLER ").first().name)
        assertEquals("Palma", catalog.search("Palma de Mallorca").first().name)
        assertTrue(catalog.search("Lluc").any { it.name == "Lluc i Son Macip" })
        assertTrue(catalog.search("   ").isEmpty())
    }

    @Test fun unsupportedSchemaIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { PlaceCatalog(99, emptyList()).validate() }
    }
}
