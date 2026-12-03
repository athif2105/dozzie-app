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
            PhaseEvent.Minimize, PhaseEvent.BubbleTap,
        )) {
            val (next, _) = reduce(Phase.Closed, event)
            assertEquals("Closed must absorb $event", Phase.Closed, next)
        }
    }

    // ── Minimize transitions ──────────────────────────────────────────────────

    @Test fun `minimize while Asking sets minimized=true and emits ShowPill`() {
        val (next, effect) = reduce(Phase.Asking(1), PhaseEvent.Minimize)
        assertEquals(Phase.Asking(1, minimized = true), next)
        assertEquals(PhaseEffect.ShowPill, effect)
    }

    @Test fun `minimize twice while Asking is a no-op`() {
        val (after1, _) = reduce(Phase.Asking(1), PhaseEvent.Minimize)
        val (after2, effect) = reduce(after1, PhaseEvent.Minimize)
        assertEquals(Phase.Asking(1, minimized = true), after2)
        assertEquals(PhaseEffect.None, effect)
    }

    @Test fun `BubbleTap while Asking minimized reopens overlay`() {
        val minimized = Phase.Asking(1, minimized = true)
        val (next, effect) = reduce(minimized, PhaseEvent.BubbleTap)
        assertEquals(Phase.Asking(1, minimized = false), next)
        assertEquals(PhaseEffect.OpenOverlay, effect)
    }

    @Test fun `result arrives while Asking minimized transitions to ResultP minimized`() {
        val (next, effect) = reduce(Phase.Asking(1, minimized = true), PhaseEvent.AskSucceeded(1))
        assertEquals(Phase.ResultP(1, minimized = true), next)
        assertEquals(PhaseEffect.ShowPill, effect)
    }

    @Test fun `error arrives while Asking minimized transitions to ErrorP minimized`() {
        val (next, effect) = reduce(Phase.Asking(1, minimized = true), PhaseEvent.AskFailed(1, AskFailureKind.NoNetwork))
        assertEquals(Phase.ErrorP(AskFailureKind.NoNetwork, 1, minimized = true), next)
        assertEquals(PhaseEffect.ShowPill, effect)
    }

    @Test fun `stop while minimized Asking still cancels (CancelAsk)`() {
        val (next, effect) = reduce(Phase.Asking(1, minimized = true), PhaseEvent.Cancel)
        assertEquals(Phase.Closed, next)
        assertEquals(PhaseEffect.CancelAsk, effect)
    }

    @Test fun `BubbleTap while ResultP minimized reopens overlay`() {
        val (next, effect) = reduce(Phase.ResultP(1, minimized = true), PhaseEvent.BubbleTap)
        assertEquals(Phase.ResultP(1, minimized = false), next)
        assertEquals(PhaseEffect.OpenOverlay, effect)
    }

    @Test fun `minimize Result ends session but keeps chat (EndSessionKeepChat)`() {
        val (next, effect) = reduce(Phase.ResultP(1), PhaseEvent.Minimize)
        assertEquals(Phase.Closed, next)
        assertEquals(PhaseEffect.EndSessionKeepChat, effect)
    }

    @Test fun `minimize minimized Result is a no-op`() {
        val (next, effect) = reduce(Phase.ResultP(1, minimized = true), PhaseEvent.Minimize)
        assertEquals(Phase.ResultP(1, minimized = true), next)
        assertEquals(PhaseEffect.None, effect)
    }

    @Test fun `new circle blocked (captureScreen gate) — CircleDone ignored while Asking`() {
        val (next, effect) = reduce(Phase.Asking(1), PhaseEvent.CircleDone)
        // Asking doesn't handle CircleDone — stays put
        assertEquals(Phase.Asking(1), next)
        assertEquals(PhaseEffect.None, effect)
    }

    @Test fun `minimize Error sets minimized=true and emits ShowPill`() {
        val (next, effect) = reduce(Phase.ErrorP(AskFailureKind.NoNetwork, 1), PhaseEvent.Minimize)
        assertEquals(Phase.ErrorP(AskFailureKind.NoNetwork, 1, minimized = true), next)
        assertEquals(PhaseEffect.ShowPill, effect)
    }

    @Test fun `BubbleTap while ErrorP minimized reopens overlay`() {
        val (next, effect) = reduce(Phase.ErrorP(AskFailureKind.NoNetwork, 1, minimized = true), PhaseEvent.BubbleTap)
        assertEquals(Phase.ErrorP(AskFailureKind.NoNetwork, 1, minimized = false), next)
        assertEquals(PhaseEffect.OpenOverlay, effect)
    }
}
