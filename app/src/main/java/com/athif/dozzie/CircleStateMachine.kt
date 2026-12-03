package com.athif.dozzie

/**
 * Pure, bitmap-free state machine for the circle-to-translate flow.
 *
 * [Phase] holds only control state (no Bitmaps) so it is JVM-unit-testable.
 * [FloatingKoalaService] owns the Bitmaps and applies [PhaseEffect]s produced here.
 *
 * Generation counter: every new ask increments `gen` so stale completions from
 * cancelled jobs can be detected and dropped.
 *
 * minimized=true means the full-screen overlay is dismissed but the session is alive.
 * The bubble's status pill shows progress while minimized.
 */

// ── Phases ────────────────────────────────────────────────────────────────────

sealed class Phase {
    object   Idle      : Phase()
    object   Selecting : Phase()
    data class Asking  (val gen: Int, val minimized: Boolean = false) : Phase()
    data class ResultP (val gen: Int, val minimized: Boolean = false) : Phase()
    data class ErrorP  (val kind: AskFailureKind, val gen: Int, val minimized: Boolean = false) : Phase()
    object   Closed    : Phase()
}

// ── Events ────────────────────────────────────────────────────────────────────

sealed class PhaseEvent {
    object Cancel    : PhaseEvent()
    object Close     : PhaseEvent()
    object Redraw    : PhaseEvent()
    object Retry     : PhaseEvent()
    object CircleDone: PhaseEvent()
    object Minimize  : PhaseEvent()  // minimize overlay while session is running
    object BubbleTap : PhaseEvent()  // tap bubble to reopen minimized session
    data class AskSucceeded(val gen: Int)                    : PhaseEvent()
    data class AskFailed   (val gen: Int, val kind: AskFailureKind) : PhaseEvent()
}

// ── Effects ───────────────────────────────────────────────────────────────────

sealed class PhaseEffect {
    data class StartAsk(val gen: Int) : PhaseEffect()
    object CancelAsk          : PhaseEffect()
    object GoSelecting        : PhaseEffect()
    object ClosedClean        : PhaseEffect()
    object ShowPill           : PhaseEffect()  // close overlay, show bubble status pill
    object OpenOverlay        : PhaseEffect()  // hide pill, open full-screen overlay
    object EndSessionKeepChat : PhaseEffect()  // recycle bitmaps, leave chat overlay open
    object None               : PhaseEffect()
}

// ── Reducer ───────────────────────────────────────────────────────────────────

fun reducePhase(state: Phase, event: PhaseEvent): Pair<Phase, PhaseEffect> = when (state) {

    is Phase.Idle -> when (event) {
        is PhaseEvent.CircleDone -> Phase.Asking(1) to PhaseEffect.StartAsk(1)
        else                     -> state to PhaseEffect.None
    }

    is Phase.Selecting -> when (event) {
        is PhaseEvent.CircleDone -> {
            val gen = 1
            Phase.Asking(gen) to PhaseEffect.StartAsk(gen)
        }
        is PhaseEvent.Cancel, is PhaseEvent.Close -> Phase.Closed to PhaseEffect.ClosedClean
        else -> state to PhaseEffect.None
    }

    is Phase.Asking -> when (event) {
        is PhaseEvent.Cancel, is PhaseEvent.Close ->
            Phase.Closed to PhaseEffect.CancelAsk
        is PhaseEvent.Minimize ->
            if (state.minimized) state to PhaseEffect.None   // already minimized — no-op
            else Phase.Asking(state.gen, minimized = true) to PhaseEffect.ShowPill
        is PhaseEvent.BubbleTap ->
            if (state.minimized) Phase.Asking(state.gen, minimized = false) to PhaseEffect.OpenOverlay
            else state to PhaseEffect.None
        is PhaseEvent.AskSucceeded ->
            if (event.gen == state.gen)
                Phase.ResultP(state.gen, minimized = state.minimized) to
                    (if (state.minimized) PhaseEffect.ShowPill else PhaseEffect.None)
            else state to PhaseEffect.None   // stale — discard
        is PhaseEvent.AskFailed ->
            if (event.gen == state.gen)
                Phase.ErrorP(event.kind, state.gen, minimized = state.minimized) to
                    (if (state.minimized) PhaseEffect.ShowPill else PhaseEffect.None)
            else state to PhaseEffect.None   // stale — discard
        else -> state to PhaseEffect.None
    }

    is Phase.ResultP -> when (event) {
        is PhaseEvent.Cancel, is PhaseEvent.Close ->
            Phase.Closed to PhaseEffect.ClosedClean
        is PhaseEvent.Minimize ->
            if (state.minimized) state to PhaseEffect.None   // double minimize — no-op
            else Phase.Closed to PhaseEffect.EndSessionKeepChat   // result minimize = end session, keep chat
        is PhaseEvent.BubbleTap ->
            if (state.minimized) Phase.ResultP(state.gen, minimized = false) to PhaseEffect.OpenOverlay
            else state to PhaseEffect.None
        else -> state to PhaseEffect.None
    }

    is Phase.ErrorP -> when (event) {
        is PhaseEvent.Retry  -> {
            val newGen = state.gen + 1
            Phase.Asking(newGen) to PhaseEffect.StartAsk(newGen)
        }
        is PhaseEvent.Redraw  -> Phase.Selecting to PhaseEffect.GoSelecting
        is PhaseEvent.Cancel,
        is PhaseEvent.Close   -> Phase.Closed to PhaseEffect.ClosedClean
        is PhaseEvent.Minimize ->
            if (state.minimized) state to PhaseEffect.None
            else Phase.ErrorP(state.kind, state.gen, minimized = true) to PhaseEffect.ShowPill
        is PhaseEvent.BubbleTap ->
            if (state.minimized) Phase.ErrorP(state.kind, state.gen, minimized = false) to PhaseEffect.OpenOverlay
            else state to PhaseEffect.None
        else -> state to PhaseEffect.None
    }

    is Phase.Closed -> state to PhaseEffect.None   // terminal; absorb all events
}
