package pl.syntaxdevteam.punisherx.api.operation

import java.util.UUID

/**
 * Identifier of one requested operation. A retry with the same identifier never creates a second punishment;
 * an outcome that was lost is looked up by this identifier.
 */
public class OperationId private constructor(
    /** Identifier value. */
    public val value: UUID,
) {

    override fun equals(other: Any?): Boolean = other is OperationId && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value.toString()

    public companion object {

        /** Returns the identifier with [value]. */
        @JvmStatic
        public fun of(value: UUID): OperationId = OperationId(value)

        /** Returns a new random identifier. */
        @JvmStatic
        public fun random(): OperationId = OperationId(UUID.randomUUID())
    }
}
