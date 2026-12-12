package pl.syntaxdevteam.punisherx.api.operation

/**
 * Why an operation was rejected. A rejected operation changed nothing.
 */
public class OperationError @JvmOverloads constructor(
    /** Kind of the error. */
    public val code: ErrorCode,
    /**
     * Values that explain the error to the executor, for example the missing capability. Never contains
     * addresses, notes, reasons or connection secrets.
     */
    details: Map<String, String> = emptyMap(),
) {

    /** Read-only copy of the details. */
    public val details: Map<String, String> = LinkedHashMap(details).let(java.util.Collections::unmodifiableMap)

    override fun equals(other: Any?): Boolean = other is OperationError && other.code == code && other.details == details

    override fun hashCode(): Int = 31 * code.hashCode() + details.hashCode()

    override fun toString(): String = if (details.isEmpty()) "OperationError($code)" else "OperationError($code, $details)"
}

/**
 * Kinds of operation errors shared by every platform and entry point (command, GUI, dialog, API).
 */
public enum class ErrorCode(
    /** `true` when the same request may succeed later without changes (for example after storage recovers). */
    public val isRetryable: Boolean,
) {
    /** The request is malformed or incomplete. */
    INVALID_REQUEST(false),

    /** A duration was given for a type that takes none (KICK). */
    DURATION_NOT_SUPPORTED(false),

    /** No known account or address matches the target. */
    TARGET_NOT_FOUND(false),

    /** More than one account matches the target; the executor must choose one explicitly. */
    TARGET_AMBIGUOUS(false),

    /** The operation needs an online session of the target and there is none. */
    TARGET_OFFLINE(false),

    /** The executor lacks the permission for this operation. */
    PERMISSION_DENIED(false),

    /** The target is protected from this operation. */
    TARGET_PROTECTED(false),

    /** The platform cannot carry out an effect the operation needs; nothing was recorded. */
    CAPABILITY_UNSUPPORTED(false),

    /** PunisherX data from 1.x was found and has not been migrated; writes are refused until it is. */
    MIGRATION_REQUIRED(false),

    /** PunisherX is starting or reconnecting to storage and does not accept writes yet. */
    NOT_READY(true),

    /** Storage refused or failed the write; nothing was recorded. */
    STORAGE_UNAVAILABLE(true),
}
