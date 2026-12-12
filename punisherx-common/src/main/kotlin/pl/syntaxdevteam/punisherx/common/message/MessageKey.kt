package pl.syntaxdevteam.punisherx.common.message

/**
 * Key of a translatable message in the language files: dot-separated lowercase segments of letters, digits,
 * `_` and `-`, for example `error.storage-unavailable`.
 *
 * Code refers to keys only through the constants in [MessageKeys], so the build can check that every key
 * used by code exists in the language files and that no unused key is left behind (decision 47).
 */
class MessageKey(val path: String) {

    init {
        require(FORMAT.matches(path)) { "Message key must be dot-separated lowercase segments: '$path'" }
    }

    override fun equals(other: Any?): Boolean = other is MessageKey && other.path == path

    override fun hashCode(): Int = path.hashCode()

    override fun toString(): String = path

    private companion object {
        val FORMAT = Regex("[a-z0-9][a-z0-9_-]*(\\.[a-z0-9][a-z0-9_-]*)*")
    }
}

/**
 * A message to show: a [key] and named values for its placeholders. Rendering (language, formatting,
 * delivery) is the job of the platform message port.
 */
class Message(val key: MessageKey, arguments: Map<String, String> = emptyMap()) {

    /** Placeholder values by name; names are lowercase identifiers. */
    val arguments: Map<String, String> = LinkedHashMap(arguments)

    init {
        arguments.keys.forEach { name ->
            require(ARGUMENT_NAME.matches(name)) { "Message argument name must be a lowercase identifier: '$name'" }
        }
    }

    override fun equals(other: Any?): Boolean = other is Message && other.key == key && other.arguments == arguments

    override fun hashCode(): Int = 31 * key.hashCode() + arguments.hashCode()

    override fun toString(): String = if (arguments.isEmpty()) "Message($key)" else "Message($key, ${arguments.keys})"

    private companion object {
        val ARGUMENT_NAME = Regex("[a-z][a-z0-9_]*")
    }
}
