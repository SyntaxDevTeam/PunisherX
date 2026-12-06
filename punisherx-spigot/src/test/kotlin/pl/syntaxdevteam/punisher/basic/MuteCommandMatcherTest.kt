package pl.syntaxdevteam.punisher.basic

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MuteCommandMatcherTest {
    private val list = listOf("msg", "tell", "r", "p msg", "/Whisper")

    @Test
    fun `matches plain and namespaced labels`() {
        assertTrue(MuteCommandMatcher.matches("/msg Alex hi", list))
        assertTrue(MuteCommandMatcher.matches("/foundationx:msg Alex hi", list))
        assertTrue(MuteCommandMatcher.matches("/minecraft:tell Alex hi", list))
        assertTrue(MuteCommandMatcher.matches("/r", list))
    }

    @Test
    fun `ignores case and slashes in entries`() {
        assertTrue(MuteCommandMatcher.matches("/MSG Alex hi", list))
        assertTrue(MuteCommandMatcher.matches("/whisper Alex hi", list))
    }

    @Test
    fun `matches multi word entries`() {
        assertTrue(MuteCommandMatcher.matches("/p msg hello", list))
        assertTrue(MuteCommandMatcher.matches("/plotsquared:p   msg hello", list))
        assertFalse(MuteCommandMatcher.matches("/p home", list))
    }

    @Test
    fun `does not match other commands`() {
        assertFalse(MuteCommandMatcher.matches("/msgtoggle", list))
        assertFalse(MuteCommandMatcher.matches("/spawn", list))
        assertFalse(MuteCommandMatcher.matches("/", list))
    }
}
