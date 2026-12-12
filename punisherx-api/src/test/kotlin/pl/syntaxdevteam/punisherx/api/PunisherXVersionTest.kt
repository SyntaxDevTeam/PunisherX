package pl.syntaxdevteam.punisherx.api

import kotlin.test.Test
import kotlin.test.assertEquals

class PunisherXVersionTest {

    @Test
    fun `reports the product version of the build`() {
        val expected = requireNotNull(System.getProperty("punisherx.expectedVersion")) {
            "The build passes the product version to the tests"
        }

        assertEquals(expected, PunisherXVersion.current)
    }
}
