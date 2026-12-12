package cat.ruteta.phone.data.routing

import org.junit.Assert.assertEquals
import org.junit.Test

class NombreRutaTest {

    @Test
    fun `quita los espacios de los lados y junta los repetidos`() {
        assertEquals("Volta pel Puig", normalizarNombreRuta("   Volta   pel  Puig  "))
    }

    @Test
    fun `corta el nombre a 100 caracteres`() {
        assertEquals(100, normalizarNombreRuta("a".repeat(150)).length)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `no acepta un nombre vacio`() {
        normalizarNombreRuta("    ")
    }
}
