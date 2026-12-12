package pl.syntaxdevteam.punisherx.paper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Checks what can be checked without a Minecraft server: the descriptor points at real classes and the runtime
 * library list is complete and expanded. Start and stop on a real server are covered by the CI smoke test (I.7).
 */
class PluginPackagingTest {

    private val descriptor: Map<String, String> = checkNotNull(javaClass.getResourceAsStream("/paper-plugin.yml"))
        .bufferedReader().use { reader ->
            reader.readLines().filter { ": " in it && !it.startsWith(" ") }
                .associate { line -> line.substringBefore(": ").trim() to line.substringAfter(": ").trim() }
        }

    @Test
    fun `descriptor names the plugin main class and the library loader`() {
        assertEquals(PunisherXNextPlugin::class.java.name, descriptor["main"])
        assertEquals(PunisherXLibraryLoader::class.java.name, descriptor["loader"])
        assertTrue(org.bukkit.plugin.java.JavaPlugin::class.java.isAssignableFrom(PunisherXNextPlugin::class.java))
        assertTrue(io.papermc.paper.plugin.loader.PluginLoader::class.java.isAssignableFrom(PunisherXLibraryLoader::class.java))
    }

    @Test
    fun `the plugin does not reuse the name of the 1x plugin`() {
        assertEquals("PunisherXNext", descriptor["name"])
    }

    @Test
    fun `runtime libraries are listed with expanded versions`() {
        val coordinates = PunisherXLibraryLoader.libraryCoordinates()

        listOf("org.jetbrains.kotlin:kotlin-stdlib", "pl.syntaxdevteam:syntaxdb-core", "org.xerial:sqlite-jdbc").forEach { library ->
            assertTrue(coordinates.any { it.startsWith("$library:") }, "missing $library")
        }
        coordinates.forEach { coordinate ->
            assertEquals(3, coordinate.split(":").size, coordinate)
            assertFalse("\${" in coordinate, coordinate)
        }
    }
}
