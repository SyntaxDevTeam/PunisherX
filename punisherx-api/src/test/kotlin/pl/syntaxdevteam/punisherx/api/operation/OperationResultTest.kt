package pl.syntaxdevteam.punisherx.api.operation

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OperationResultTest {

    private val operationId = OperationId.of(UUID.fromString("9e8d7c6b-5a49-4382-a716-1f2e3d4c5b6a"))

    @Test
    fun `committed result reports incomplete effects`() {
        val applied = OperationResult.Committed(operationId, "ban", listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.APPLIED)))
        val skipped = OperationResult.Committed(operationId, "ban", listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.SKIPPED_SESSION_ENDED)))
        val pending = OperationResult.Committed(
            operationId,
            "ban",
            listOf(EffectReport(EffectKind.NOTIFY_TARGET, EffectStatus.APPLIED), EffectReport(EffectKind.DISCONNECT, EffectStatus.PENDING)),
        )
        val failed = OperationResult.Committed(operationId, "ban", listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.FAILED)))

        assertFalse(applied.hasIncompleteEffects())
        assertFalse(skipped.hasIncompleteEffects())
        assertFalse(OperationResult.Committed(operationId, "warn", emptyList()).hasIncompleteEffects())
        assertTrue(pending.hasIncompleteEffects())
        assertTrue(failed.hasIncompleteEffects())
    }

    @Test
    fun `committed effects do not follow later changes of the caller list`() {
        val effects = mutableListOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.APPLIED))
        val result = OperationResult.Committed(operationId, Unit, effects)
        effects += EffectReport(EffectKind.DISCONNECT, EffectStatus.FAILED)

        assertEquals(1, result.effects.size)
        assertFalse(result.hasIncompleteEffects())
        assertFailsWith<UnsupportedOperationException> { (result.effects as MutableList<EffectReport>).clear() }
    }

    @Test
    fun `results compare by value`() {
        val error = OperationError(ErrorCode.CAPABILITY_UNSUPPORTED, mapOf("capability" to "WORLD_EFFECTS"))

        assertEquals(OperationResult.Rejected<String>(operationId, error), OperationResult.Rejected<String>(operationId, error))
        assertEquals<OperationResult<Any>>(OperationResult.Unknown<String>(operationId), OperationResult.Unknown<Int>(operationId))
        assertEquals(OperationError(ErrorCode.TARGET_NOT_FOUND), OperationError(ErrorCode.TARGET_NOT_FOUND, emptyMap()))
    }

    @Test
    fun `error details are a read-only copy`() {
        val details = mutableMapOf("capability" to "DIALOGS")
        val error = OperationError(ErrorCode.CAPABILITY_UNSUPPORTED, details)
        details["capability"] = "WORLD_EFFECTS"

        assertEquals("DIALOGS", error.details["capability"])
        assertFailsWith<UnsupportedOperationException> { (error.details as MutableMap<String, String>).clear() }
    }

    @Test
    fun `only transient errors are retryable`() {
        assertEquals(
            setOf(ErrorCode.NOT_READY, ErrorCode.STORAGE_UNAVAILABLE),
            ErrorCode.entries.filter { it.isRetryable }.toSet(),
        )
    }
}
