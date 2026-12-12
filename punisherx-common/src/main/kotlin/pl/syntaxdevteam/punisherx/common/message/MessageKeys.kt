package pl.syntaxdevteam.punisherx.common.message

import pl.syntaxdevteam.punisherx.api.operation.ErrorCode

/**
 * Catalog of message keys used by PunisherX code. Every key is declared here once; [all] lists them for
 * the build checks against the language files (decision 47).
 */
object MessageKeys {

    private val registered = LinkedHashMap<String, MessageKey>()

    private fun key(path: String): MessageKey {
        val key = MessageKey(path)
        check(registered.putIfAbsent(path, key) == null) { "Message key '$path' is declared twice" }
        return key
    }

    val ERROR_INVALID_REQUEST: MessageKey = key("error.invalid-request")
    val ERROR_DURATION_NOT_SUPPORTED: MessageKey = key("error.duration-not-supported")
    val ERROR_TARGET_NOT_FOUND: MessageKey = key("error.target-not-found")
    val ERROR_TARGET_AMBIGUOUS: MessageKey = key("error.target-ambiguous")
    val ERROR_TARGET_OFFLINE: MessageKey = key("error.target-offline")
    val ERROR_PERMISSION_DENIED: MessageKey = key("error.permission-denied")
    val ERROR_TARGET_PROTECTED: MessageKey = key("error.target-protected")
    val ERROR_CAPABILITY_UNSUPPORTED: MessageKey = key("error.capability-unsupported")
    val ERROR_MIGRATION_REQUIRED: MessageKey = key("error.migration-required")
    val ERROR_NOT_READY: MessageKey = key("error.not-ready")
    val ERROR_STORAGE_UNAVAILABLE: MessageKey = key("error.storage-unavailable")

    /** A duration-shaped argument that is zero, negative or too long. */
    val DURATION_OUT_OF_RANGE: MessageKey = key("duration.out-of-range")

    /** Screen of a permanently banned player (disconnect and refused login). Arguments: `reason`. */
    val BAN_SCREEN_PERMANENT: MessageKey = key("punishment.ban.screen.permanent")

    /** Screen of a temporarily banned player. Arguments: `reason`, `expires_at` (ISO-8601 instant). */
    val BAN_SCREEN_TEMPORARY: MessageKey = key("punishment.ban.screen.temporary")

    /** Login refused because the punishment state could not be read (decision F-01). */
    val LOGIN_STATE_UNAVAILABLE: MessageKey = key("login.state-unavailable")

    /** Every declared key, in declaration order. */
    val all: List<MessageKey>
        get() = registered.values.toList()

    /** Returns the message key that explains [code] to the executor. */
    fun forError(code: ErrorCode): MessageKey = when (code) {
        ErrorCode.INVALID_REQUEST -> ERROR_INVALID_REQUEST
        ErrorCode.DURATION_NOT_SUPPORTED -> ERROR_DURATION_NOT_SUPPORTED
        ErrorCode.TARGET_NOT_FOUND -> ERROR_TARGET_NOT_FOUND
        ErrorCode.TARGET_AMBIGUOUS -> ERROR_TARGET_AMBIGUOUS
        ErrorCode.TARGET_OFFLINE -> ERROR_TARGET_OFFLINE
        ErrorCode.PERMISSION_DENIED -> ERROR_PERMISSION_DENIED
        ErrorCode.TARGET_PROTECTED -> ERROR_TARGET_PROTECTED
        ErrorCode.CAPABILITY_UNSUPPORTED -> ERROR_CAPABILITY_UNSUPPORTED
        ErrorCode.MIGRATION_REQUIRED -> ERROR_MIGRATION_REQUIRED
        ErrorCode.NOT_READY -> ERROR_NOT_READY
        ErrorCode.STORAGE_UNAVAILABLE -> ERROR_STORAGE_UNAVAILABLE
    }
}
