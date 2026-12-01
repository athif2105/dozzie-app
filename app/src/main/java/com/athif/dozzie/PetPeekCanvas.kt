package com.athif.dozzie

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// ─────────────────────────────────────────────────────────────────────────────
// Whack-a-mole peek dispatcher: renders only the pet's head + chin + paws.
// Each peek lives next to its full art in the pet's own canvas file, so it
// reuses that pet's real head drawing. Used ONLY by the whack-a-mole game.

@Composable
internal fun PetPeekCanvas(
    petId: String,
    happyTrigger: Int,
    onHappyDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (petId) {
        "otter"    -> OtterPeekCanvas(modifier = modifier, happyTrigger = happyTrigger, onHappyDone = onHappyDone)
        "capybara" -> CapybaraPeekCanvas(modifier = modifier, happyTrigger = happyTrigger, onHappyDone = onHappyDone)
        "fox"      -> FoxPeekCanvas(modifier = modifier, happyTrigger = happyTrigger, onHappyDone = onHappyDone)
        else       -> KoalaPeekCanvas(modifier = modifier, happyTrigger = happyTrigger, onHappyDone = onHappyDone)
    }
}
