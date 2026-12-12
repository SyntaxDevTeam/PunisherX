package pl.syntaxdevteam.punisherx.api.operation

import java.util.Collections

/**
 * Outcome of an operation. The decision (was anything recorded?) is separate from its effects on players
 * (was a session disconnected?), so success is reported only for what really happened.
 *
 * @param T value recorded by a committed operation, for example a punishment.
 */
public sealed class OperationResult<out T> {

    /** Operation this result belongs to. */
    public abstract val operationId: OperationId

    /**
     * The decision was durably recorded. [effects] report what happened on the platform afterwards; an effect
     * that is pending or failed does not undo the recorded decision.
     */
    public class Committed<out T>(
        override val operationId: OperationId,
        /** Recorded value. */
        public val value: T,
        effects: List<EffectReport>,
    ) : OperationResult<T>() {

        /** Effects of the operation in the order they were planned. */
        public val effects: List<EffectReport> = Collections.unmodifiableList(effects.toList())

        /** `true` when an effect is still pending or has failed. */
        public fun hasIncompleteEffects(): Boolean = effects.any { it.status == EffectStatus.PENDING || it.status == EffectStatus.FAILED }

        override fun equals(other: Any?): Boolean =
            other is Committed<*> && other.operationId == operationId && other.value == value && other.effects == effects

        override fun hashCode(): Int = 31 * (31 * operationId.hashCode() + (value?.hashCode() ?: 0)) + effects.hashCode()

        override fun toString(): String = "Committed($operationId, $value, $effects)"
    }

    /** Nothing was recorded and no effect was carried out. */
    public class Rejected<out T>(
        override val operationId: OperationId,
        /** Why the operation was rejected. */
        public val error: OperationError,
    ) : OperationResult<T>() {

        override fun equals(other: Any?): Boolean = other is Rejected<*> && other.operationId == operationId && other.error == error

        override fun hashCode(): Int = 31 * operationId.hashCode() + error.hashCode()

        override fun toString(): String = "Rejected($operationId, $error)"
    }

    /**
     * The write was sent but its outcome is not known (for example a timeout). The operation must be looked up
     * by [operationId]; blindly repeating it with a new identifier could create a second punishment.
     */
    public class Unknown<out T>(
        override val operationId: OperationId,
    ) : OperationResult<T>() {

        override fun equals(other: Any?): Boolean = other is Unknown<*> && other.operationId == operationId

        override fun hashCode(): Int = operationId.hashCode()

        override fun toString(): String = "Unknown($operationId)"
    }
}

/** Effect of a recorded decision carried out on a platform. */
public enum class EffectKind {
    /** Disconnecting the target's session. */
    DISCONNECT,

    /** Telling the target about the punishment. */
    NOTIFY_TARGET,
}

/** State of one effect. */
public enum class EffectStatus {
    /** Carried out. */
    APPLIED,

    /** Waiting to be carried out (for example on another node or thread). */
    PENDING,

    /** Not needed any more: the session it was meant for has ended. */
    SKIPPED_SESSION_ENDED,

    /** Could not be carried out. */
    FAILED,
}

/** What happened to one effect of an operation. */
public class EffectReport(
    /** Effect. */
    public val kind: EffectKind,
    /** State of the effect. */
    public val status: EffectStatus,
) {

    override fun equals(other: Any?): Boolean = other is EffectReport && other.kind == kind && other.status == status

    override fun hashCode(): Int = 31 * kind.hashCode() + status.hashCode()

    override fun toString(): String = "$kind=$status"
}
