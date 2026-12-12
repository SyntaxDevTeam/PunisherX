package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId

/**
 * A concrete permission node, for example `punisherx.cmd.ban`: dot-separated lowercase segments of letters,
 * digits, `_` and `-`. Wildcards are not nodes; grouping nodes (`punisherx.cmd.*`) are declared as children in
 * the platform descriptors (decision 4), so the platform resolves them.
 */
class PermissionNode(val path: String) {

    init {
        require(FORMAT.matches(path)) { "Permission node must be dot-separated lowercase segments: '$path'" }
    }

    override fun equals(other: Any?): Boolean = other is PermissionNode && other.path == path

    override fun hashCode(): Int = path.hashCode()

    override fun toString(): String = path

    private companion object {
        val FORMAT = Regex("[a-z0-9][a-z0-9_-]*(\\.[a-z0-9][a-z0-9_-]*)*")
    }
}

/** Answer of the platform permission system for one player and node. */
enum class PermissionState {
    /** The player has the node. */
    GRANTED,

    /** The player does not have the node. */
    DENIED,

    /**
     * The platform cannot tell, for example for an offline player without a permission plugin that can load
     * offline users. Core decides what this means for each rule; it never means [GRANTED].
     */
    UNKNOWN,
}

/**
 * Port: the platform permission system.
 *
 * The adapter only reports what the platform resolves for the node: no own wildcards, no legacy node maps, no
 * passes for operators beyond what the platform itself applies (decision 4, U-9). Which node an operation needs,
 * what the console may do and how protection (`bypass`) works are decided in core, once for every platform.
 * Online players must be answered without blocking I/O; offline players may need a permission plugin lookup.
 */
fun interface PermissionChecker {

    /** Returns whether [player] has [node]. */
    suspend fun check(player: PlayerId, node: PermissionNode): PermissionState
}
