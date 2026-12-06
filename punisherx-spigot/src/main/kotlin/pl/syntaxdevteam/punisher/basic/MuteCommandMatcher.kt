package pl.syntaxdevteam.punisher.basic

import java.util.Locale

/**
 * Matches a command line against `mute.cmd`, ignoring case and a `plugin:` namespace on the
 * label, so `/foundationx:msg` or `/MSG` is caught by `msg`. Entries with several words, such
 * as `p msg`, match the start of the command line.
 */
internal object MuteCommandMatcher {
    private val WHITESPACE = Regex("\\s+")

    fun matches(message: String, muteCommands: List<String>): Boolean {
        val line = normalize(message)
        if (line.isEmpty()) return false
        return muteCommands.any { raw ->
            val entry = normalize(raw)
            entry.isNotEmpty() && (line == entry || line.startsWith("$entry "))
        }
    }

    private fun normalize(text: String): String {
        val words = text.trim().removePrefix("/").lowercase(Locale.ROOT).split(WHITESPACE)
        if (words[0].isEmpty()) return ""
        return (listOf(words[0].substringAfter(':')) + words.drop(1)).joinToString(" ")
    }
}
