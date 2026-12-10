package pl.syntaxdevteam.punisherx.api.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CapabilityCatalogTest {

    @Test
    fun `undeclared capability is unsupported`() {
        val catalog = CapabilityCatalog.builder().build()

        PlatformCapability.entries.forEach { capability ->
            assertEquals(CapabilitySupport.UNSUPPORTED, catalog.support(capability), capability.name)
            assertFalse(catalog.isAvailable(capability))
        }
    }

    @Test
    fun `declared support levels are reported`() {
        val catalog = CapabilityCatalog.builder()
            .declare(PlatformCapability.MUTE_CHAT, CapabilitySupport.LIMITED)
            .declare(PlatformCapability.DIALOGS, CapabilitySupport.SUPPORTED)
            .declare(PlatformCapability.WORLD_EFFECTS, CapabilitySupport.UNSUPPORTED)
            .build()

        assertEquals(CapabilitySupport.LIMITED, catalog.support(PlatformCapability.MUTE_CHAT))
        assertTrue(catalog.isAvailable(PlatformCapability.MUTE_CHAT))
        assertTrue(catalog.isAvailable(PlatformCapability.DIALOGS))
        assertFalse(catalog.isAvailable(PlatformCapability.WORLD_EFFECTS))
        assertEquals(
            listOf(PlatformCapability.DIALOGS, PlatformCapability.WORLD_EFFECTS, PlatformCapability.MUTE_CHAT),
            catalog.declared().keys.toList(),
        )
    }

    @Test
    fun `capability may be declared once`() {
        val builder = CapabilityCatalog.builder().declare(PlatformCapability.DIALOGS, CapabilitySupport.SUPPORTED)

        assertFailsWith<IllegalStateException> { builder.declare(PlatformCapability.DIALOGS, CapabilitySupport.UNSUPPORTED) }
    }

    @Test
    fun `catalog does not change after build`() {
        val builder = CapabilityCatalog.builder().declare(PlatformCapability.DIALOGS, CapabilitySupport.SUPPORTED)
        val catalog = builder.build()
        builder.declare(PlatformCapability.MUTE_CHAT, CapabilitySupport.SUPPORTED)

        assertFalse(catalog.isAvailable(PlatformCapability.MUTE_CHAT))
        assertFailsWith<UnsupportedOperationException> {
            (catalog.declared() as MutableMap<PlatformCapability, CapabilitySupport>).clear()
        }
    }
}
