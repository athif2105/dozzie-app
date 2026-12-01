package com.athif.dozzie

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private data class Pet(
    val id: String,
    val name: String,
    val tagline: String,
)

private val PETS = listOf(
    Pet("koala",    "Koko",   "Sleepy, calm and always cozy."),
    Pet("otter",    "Ottie",  "Playful and curious. Loves to explore."),
    Pet("capybara", "Capy",   "Chill, gentle and always at peace."),
    Pet("fox",      "Foxie",  "Clever, quick and always curious."),
)

@Composable
private fun PetIllustration(petId: String, size: Dp) {
    when (petId) {
        "koala"    -> KoalaCanvas(modifier = Modifier.size(size))
        "otter"    -> OtterCanvas(modifier = Modifier.size(size))
        "capybara" -> CapybaraCanvas(modifier = Modifier.size(size))
        "fox"      -> FoxCanvas(modifier = Modifier.size(size))
    }
}

private val ANIM    = tween<Float>(380, easing = FastOutSlowInEasing)
private val ANIM_DP = tween<Dp>(380, easing = FastOutSlowInEasing)

@Composable
fun ChooseDozzieScreen(navController: NavController) {
    val context   = LocalContext.current
    val scope     = rememberCoroutineScope()
    var index     by remember { mutableIntStateOf(0) }
    var dragTotal by remember { mutableFloatStateOf(0f) }

    // Opened from Settings → return there instead of continuing the onboarding flow
    val fromSettings = navController.currentBackStackEntry?.arguments?.getString("from") == "settings"

    // Pre-select the pet the user already has when opened from Settings
    LaunchedEffect(Unit) {
        if (fromSettings) {
            val current = AppPreferences.selectedPet(context).first()
            val i = PETS.indexOfFirst { it.id == current }
            if (i >= 0) index = i
        }
    }

    fun choose() {
        scope.launch {
            AppPreferences.setSelectedPet(context, PETS[index].id)
            AppPreferences.setPetChosen(context, true)
            if (fromSettings) {
                navController.popBackStack()
            } else {
                navController.navigate(Routes.OVERLAY_PERMISSION) {
                    popUpTo(Routes.CHOOSE_DOZZIE) { inclusive = true }
                }
            }
        }
    }

    // Outer BoxWithConstraints lets all responsive values derive from real available height,
    // so the layout adapts to small screens and large system font sizes without clipping.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream)
            .systemBarsPadding(),
    ) {
        val screenH      = maxHeight
        // Title top padding: 10 % of height, clamped so it's never too cramped or too far
        val titleTopPad  = (screenH * 0.10f).coerceIn(24.dp, 100.dp)
        // Carousel uses 38 % of height; illustrations scale proportionally inside it
        val carouselH    = (screenH * 0.38f).coerceIn(160.dp, 290.dp)
        val petSize      = (carouselH * 0.83f).coerceIn(110.dp, 240.dp)
        // Shift carousel slightly above center to leave room for the bottom section
        val carouselOffY = -((screenH * 0.04f).coerceIn(0.dp, 40.dp))
        // Bottom section padding and name-to-button spacer
        val btmPad       = (screenH * 0.065f).coerceIn(16.dp, 56.dp)
        val midSpacer    = (screenH * 0.055f).coerceIn(16.dp, 48.dp)

        Box(modifier = Modifier.fillMaxSize()) {

            // ── Title — pinned to top ────────────────────────────────────────
            Text(
                text       = "Choose your Dozzie",
                fontFamily = Fredoka,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 32.sp,
                color      = KoalaDark,
                textAlign  = TextAlign.Center,
                modifier   = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = titleTopPad, start = 24.dp, end = 24.dp),
            )

            // ── Carousel — centred with upward nudge ─────────────────────────
            BoxWithConstraints(
                modifier         = Modifier
                    .align(Alignment.Center)
                    .offset(y = carouselOffY)
                    .fillMaxWidth()
                    .height(carouselH)
                    .clipToBounds()
                    .pointerInput(index) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragTotal < -40f && index < PETS.size - 1) index++
                                else if (dragTotal > 40f && index > 0) index--
                                dragTotal = 0f
                            },
                            onDragCancel = { dragTotal = 0f },
                            onHorizontalDrag = { _, amount -> dragTotal += amount },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val step = maxWidth * 0.46f

                PETS.forEachIndexed { i, pet ->
                    val dist = i - index

                    val animOffset by animateDpAsState(
                        targetValue   = step * dist,
                        animationSpec = ANIM_DP,
                        label         = "offset$i",
                    )
                    val animScale by animateFloatAsState(
                        targetValue   = if (dist == 0) 1f else 0.58f,
                        animationSpec = ANIM,
                        label         = "scale$i",
                    )
                    val animAlpha by animateFloatAsState(
                        targetValue   = when {
                            kotlin.math.abs(dist) > 1 -> 0f
                            dist == 0                 -> 1f
                            else                      -> 0.45f
                        },
                        animationSpec = ANIM,
                        label         = "alpha$i",
                    )

                    Box(
                        modifier         = Modifier
                            .zIndex(if (dist == 0) 1f else 0f)
                            .offset(x = animOffset)
                            .scale(animScale)
                            .alpha(animAlpha)
                            .then(
                                if (kotlin.math.abs(dist) == 1)
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                    ) { index = i }
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PetIllustration(pet.id, petSize)
                    }
                }
            }

            // ── Name / description / button — pinned to bottom ───────────────
            Column(
                modifier            = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = btmPad),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text       = PETS[index].name,
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 26.sp,
                    color      = KoalaDark,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text       = PETS[index].tagline,
                    fontFamily = Nunito,
                    fontSize   = 16.sp,
                    color      = MutedText,
                    textAlign  = TextAlign.Center,
                    modifier   = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(midSpacer))
                PrimaryButton(
                    text     = "Choose ${PETS[index].name}",
                    onClick  = { choose() },
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
    }
}
