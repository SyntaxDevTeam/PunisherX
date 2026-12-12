package pl.syntaxdevteam.punisherx.common.message

import pl.syntaxdevteam.punisherx.api.operation.ErrorCode
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MessageKeysTest {

    @Test
    fun `every key constant is listed in the catalog`() {
        val constants = MessageKeys::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == MessageKey::class.java }
            .map { it.isAccessible = true; it.get(null) as MessageKey }

        assertEquals(constants.toSet(), MessageKeys.all.toSet())
        assertEquals(MessageKeys.all.size, MessageKeys.all.map { it.path }.toSet().size, "paths are unique")
    }

    @Test
    fun `every error code has its own message`() {
        val keys = ErrorCode.entries.map(MessageKeys::forError)

        assertEquals(ErrorCode.entries.size, keys.toSet().size)
        keys.forEach { key -> assertEquals("error", key.path.substringBefore('.'), key.path) }
    }

    @Test
    fun `key path uses dot-separated lowercase segments`() {
        listOf("error.target-not-found", "banip.not_found", "gui.page2").forEach { MessageKey(it) }
        listOf("", "Error.x", "error..x", ".error", "error.", "error x", "error.-x").forEach { path ->
            assertFailsWith<IllegalArgumentException>(path) { MessageKey(path) }
        }
    }

    @Test
    fun `message arguments use lowercase names and keep order`() {
        val message = Message(MessageKeys.ERROR_CAPABILITY_UNSUPPORTED, linkedMapOf("capability" to "DIALOGS", "platform_name" to "Spigot"))

        assertEquals(listOf("capability", "platform_name"), message.arguments.keys.toList())
        assertFailsWith<IllegalArgumentException> { Message(MessageKeys.ERROR_NOT_READY, mapOf("Player" to "x")) }
        assertEquals("Message(error.capability-unsupported, [capability, platform_name])", message.toString())
    }
}
