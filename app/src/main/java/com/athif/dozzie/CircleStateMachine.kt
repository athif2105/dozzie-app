package com.athif.dozzie

/**
 * Pure, bitmap-free state machine for the circle-to-translate flow.
 *
 * [Phase] holds only control state (no Bitmaps) so it is JVM-unit-testable.
 * [FloatingKoalaService] owns the Bitmaps and applies [PhaseEffect]s produced here.
 *
 * Generation counter: every new ask increments `gen` so stale completions from
 * cancelled jobs can be detected and dropped.
 */

// ── Phases ────────────────────────────────────────────────────────────────────

sealed class Phase {
    object   Idle      : Phase()
    object   Selecting : Phase()
    data class Asking  (val gen: Int) : Phase()
    data class ResultP (val gen: Int) : Phase()
    data class ErrorP  (val kind: AskFailureKind, val gen: Int) : Phase()
    object   Closed    : Phase()
}

// ── Events ────────────────────────────────────────────────────────────────────

sealed class PhaseEvent {
    object Cancel    : PhaseEvent()
    object Close     : PhaseEvent()
    object Redraw    : PhaseEvent()
    object Retry     : PhaseEvent()
    object CircleDone: PhaseEvent()
    data class AskSucceeded(val gen: Int)                    : PhaseEvent()
    data class AskFailed   (val gen: Int, val kind: AskFailureKind) : PhaseEvent()
}

// ── Effects ───────────────────────────────────────────────────────────────────

sealed class PhaseEffect {
    data class StartAsk(val gen: Int) : PhaseEffect()
    object CancelAsk    : PhaseEffect()
    object GoSelecting  : PhaseEffect()
    object ClosedClean  : PhaseEffect()
    object None         : PhaseEffect()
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
        is PhaseEvent.AskSucceeded ->
            if (event.gen == state.gen) Phase.ResultP(state.gen) to PhaseEffect.None
            else state to PhaseEffect.None   // stale — discard
        is PhaseEvent.AskFailed ->
            if (event.gen == state.gen) Phase.ErrorP(event.kind, state.gen) to PhaseEffect.None
            else state to PhaseEffect.None   // stale — discard
        else -> state to PhaseEffect.None
    }

    is Phase.ResultP -> when (event) {
        is PhaseEvent.Cancel, is PhaseEvent.Close -> Phase.Closed to PhaseEffect.ClosedClean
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
        else -> state to PhaseEffect.None
    }

    is Phase.Closed -> state to PhaseEffect.None   // terminal; absorb all events
}
