package cat.ruteta.phone.data.activities

import cat.ruteta.phone.data.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityTypeApiValueTest {

    @Test
    fun `se envian los nombres en ingles que acepta la API`() {
        assertEquals("RUNNING", ActivityType.RUNNING.toUploadApiValue())
        assertEquals("WALKING", ActivityType.WALKING.toUploadApiValue())
    }

    @Test
    fun `los nombres antiguos guardados se siguen leyendo y se envian en ingles`() {
        assertEquals("RUNNING", ActivityType.fromStored("CARRERA")!!.toUploadApiValue())
        assertEquals("WALKING", ActivityType.fromStored("EXCURSION")!!.toUploadApiValue())
        assertEquals("WALKING", ActivityType.fromStored("CAMINAR")!!.toUploadApiValue())
    }
}
