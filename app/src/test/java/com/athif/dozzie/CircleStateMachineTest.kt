package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CircleStateMachineTest {

    private fun reduce(state: Phase, event: PhaseEvent) = reducePhase(state, event)

    // ── Cancel ────────────────────────────────────────────────────────────────

    @Test fun `cancel while Asking goes to Closed, not Error`() {
        val (next, effect) = reduce(Phase.Asking(1), PhaseEvent.Cancel)
        assertEquals(Phase.Closed, next)
        assertEquals(PhaseEffect.CancelAsk, effect)
    }

    @Test fun `cancel emits CancelAsk not ClosedClean`() {
        val (_, effect) = reduce(Phase.Asking(2), PhaseEvent.Cancel)
        assertEquals(PhaseEffect.CancelAsk, effect)
    }

    // ── Error transitions ─────────────────────────────────────────────────────

    @Test fun `Error + Retry transitions to Asking with incremented gen`() {
        val (next, effect) = reduce(Phase.ErrorP(AskFailureKind.UpstreamError, 1), PhaseEvent.Retry)
        assertTrue(next is Phase.Asking)
        assertEquals(2, (next as Phase.Asking).gen)
        assertEquals(PhaseEffect.StartAsk(2), effect)
    }

    @Test fun `Error + Redraw transitions to Selecting`() {
        val (next, effect) = reduce(Phase.ErrorP(AskFailureKind.NoNetwork, 1), PhaseEvent.Redraw)
        assertEquals(Phase.Selecting, next)
        assertEquals(PhaseEffect.GoSelecting, effect)
    }

    @Test fun `Error + Close transitions to Closed`() {
        val (next, _) = reduce(Phase.ErrorP(AskFailureKind.RateLimited, 1), PhaseEvent.Close)
        assertEquals(Phase.Closed, next)
    }

    // ── Double-tap Retry debounce ─────────────────────────────────────────────

    @Test fun `double Retry — only one StartAsk emitted`() {
        // First Retry: Error -> Asking(2) + StartAsk(2)
        val (after1, effect1) = reduce(Phase.ErrorP(AskFailureKind.UpstreamError, 1), PhaseEvent.Retry)
        assertEquals(PhaseEffect.StartAsk(2), effect1)
        // Second Retry while already Asking: ignored (Asking does not handle Retry)
        val (after2, effect2) = reduce(after1, PhaseEvent.Retry)
        assertEquals(after1, after2)   // no state change
        assertEquals(PhaseEffect.None, effect2)
    }

    // ── Stale result after Cancel ─────────────────────────────────────────────

    @Test fun `stale AskSucceeded after Cancel is absorbed by Closed`() {
        // Cancel puts us in Closed
        val (closed, _) = reduce(Phase.Asking(1), PhaseEvent.Cancel)
        assertEquals(Phase.Closed, closed)
        // Late AskSucceeded from the cancelled job arrives: must stay Closed
        val (still, _) = reduce(closed, PhaseEvent.AskSucceeded(1))
        assertEquals(Phase.Closed, still)
    }

    @Test fun `AskSucceeded with wrong gen is dropped`() {
        val (next, _) = reduce(Phase.Asking(2), PhaseEvent.AskSucceeded(1))
        assertTrue(next is Phase.Asking)   // unchanged
    }

    @Test fun `AskFailed with wrong gen is dropped`() {
        val (next, _) = reduce(Phase.Asking(3), PhaseEvent.AskFailed(1, AskFailureKind.NoNetwork))
        assertTrue(next is Phase.Asking)   // unchanged
    }

    // ── Cancel during Retry ───────────────────────────────────────────────────

    @Test fun `cancel during Retry (while Asking again) goes to Closed`() {
        // Retry: Error -> Asking(2)
        val (asking2, _) = reduce(Phase.ErrorP(AskFailureKind.UpstreamError, 1), PhaseEvent.Retry)
        // User cancels before the new ask finishes
        val (next, effect) = reduce(asking2, PhaseEvent.Cancel)
        assertEquals(Phase.Closed, next)
        assertEquals(PhaseEffect.CancelAsk, effect)
    }

    // ── Cancel after result ───────────────────────────────────────────────────

    @Test fun `cancel after result arrived goes to Closed`() {
        val (next, _) = reduce(Phase.ResultP(1), PhaseEvent.Cancel)
        assertEquals(Phase.Closed, next)
    }

    // ── Closed is terminal ────────────────────────────────────────────────────

    @Test fun `Closed absorbs all further events`() {
        for (event in listOf(
            PhaseEvent.Cancel, PhaseEvent.Close, PhaseEvent.Retry, PhaseEvent.Redraw,
            PhaseEvent.CircleDone, PhaseEvent.AskSucceeded(99), PhaseEvent.AskFailed(99, AskFailureKind.UpstreamError),
        )) {
            val (next, _) = reduce(Phase.Closed, event)
            assertEquals("Closed must absorb $event", Phase.Closed, next)
        }
    }
}
