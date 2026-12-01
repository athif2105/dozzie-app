package com.athif.dozzie

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────

private enum class RpsChoice { ROCK, PAPER, SCISSORS }

private fun RpsChoice.beats(other: RpsChoice) =
    (this == RpsChoice.ROCK     && other == RpsChoice.SCISSORS) ||
    (this == RpsChoice.PAPER    && other == RpsChoice.ROCK)     ||
    (this == RpsChoice.SCISSORS && other == RpsChoice.PAPER)

private fun RpsChoice.label() = when (this) {
    RpsChoice.ROCK     -> "Rock"
    RpsChoice.PAPER    -> "Paper"
    RpsChoice.SCISSORS -> "Scissors"
}

private fun RpsChoice.drawableRes() = when (this) {
    RpsChoice.ROCK     -> R.drawable.ic_rps_rock
    RpsChoice.PAPER    -> R.drawable.ic_rps_paper
    RpsChoice.SCISSORS -> R.drawable.ic_rps_scissors
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun RockPaperScissorsScreen(navController: NavController) {
    val context    = LocalContext.current
    val scope      = rememberCoroutineScope()
    val petId      by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val petNameStr = petName(petId)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val compact        = screenHeightDp < 680
    val screenWidth    = LocalConfiguration.current.screenWidthDp.dp
    val handSize       = screenWidth * 0.38f
    val screenDensity  = LocalDensity.current.density
    val slamDistPx     = screenWidth.value * screenDensity * 0.52f

    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val haptic = LocalHapticFeedback.current

    val petLargeSize = if (compact) 128.dp else 160.dp   // same as Tic-tac-toe

    // ── Match state ───────────────────────────────────────────────────────────
    var playerScore  by remember { mutableIntStateOf(0) }
    var petScore     by remember { mutableIntStateOf(0) }
    var showMatchEnd by remember { mutableStateOf(false) }

    // ── Round state ───────────────────────────────────────────────────────────
    var playerChoice by remember { mutableStateOf<RpsChoice?>(null) }
    var petChoice    by remember { mutableStateOf<RpsChoice?>(null) }
    var roundResult  by remember { mutableStateOf<String?>(null) }
    var resolving    by remember { mutableStateOf(false) }
    var countdown    by remember { mutableStateOf<Int?>(null) }
    var showReveal   by remember { mutableStateOf(false) }
    var chosenChoice by remember { mutableStateOf<RpsChoice?>(null) }
    var showBubble   by remember { mutableStateOf(false) }
    var bubbleText   by remember { mutableStateOf("") }
    val playerHandX      = remember { Animatable(1f) }
    val petHandX         = remember { Animatable(1f) }
    val shakeOffset      = remember { Animatable(0f) }
    val particleProgress = remember { Animatable(0f) }
    var showParticles    by remember { mutableStateOf(false) }
    var showConfetti     by remember { mutableStateOf(false) }
    val confettiProgress = remember { Animatable(0f) }
    // Deterministic layout: x0, driftFreq, driftAmp, fallSpeed, colorIdx, sizeDp
    val confettiParticles = remember {
        List(40) { i -> floatArrayOf(
            (i / 40f + (i % 7) * 0.03f) % 1f,
            2.5f + (i % 5) * 0.6f,
            0.025f + (i % 4) * 0.012f,
            0.45f + (i % 7) * 0.08f,
            (i % 6).toFloat(),
            6f + (i % 5) * 2.5f,
        )}
    }

    LaunchedEffect(showConfetti) {
        if (!showConfetti) { confettiProgress.snapTo(0f); return@LaunchedEffect }
        confettiProgress.snapTo(0f)
        confettiProgress.animateTo(1f, tween(2200))
        showConfetti = false
    }

    // ── Reveal outcome animations ─────────────────────────────────────────────
    val winnerPulse     = remember { Animatable(1f) }
    val loserDropY      = remember { Animatable(0f) }
    val loserTilt       = remember { Animatable(0f) }
    val loserAlpha      = remember { Animatable(1f) }
    val wobbleAngle     = remember { Animatable(0f) }
    val resultTextScale = remember { Animatable(0.35f) }
    val resultTextAlpha = remember { Animatable(0f) }

    val bubbleAlpha by animateFloatAsState(if (showBubble) 1f else 0f, if (reduceMotion) snap() else tween(180), label = "bubbleA")
    val bubbleScale by animateFloatAsState(if (showBubble) 1f else 0.75f, if (reduceMotion) snap() else tween(180), label = "bubbleS")

    val matchOver      = playerScore >= 2 || petScore >= 2
    val matchEndReady  = showMatchEnd && !resolving

    // ── Match-end popup entrance: scrim/card fade + springy pop ───────────────
    val overlayAlpha  = remember { Animatable(0f) }
    val overlaySpring = remember { Animatable(0f) }
    val bgWinFlash    = remember { Animatable(0f) }

    LaunchedEffect(matchEndReady) {
        if (!matchEndReady) {
            overlayAlpha.snapTo(0f); overlaySpring.snapTo(0f)
            return@LaunchedEffect
        }
        if (reduceMotion) {
            overlayAlpha.snapTo(1f); overlaySpring.snapTo(1f)
            return@LaunchedEffect
        }
        coroutineScope {
            launch { overlayAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
            launch { overlaySpring.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 360f)) }
        }
    }

    // Background flash on each score point
    LaunchedEffect(playerScore, petScore) {
        if (playerScore + petScore == 0 || reduceMotion) return@LaunchedEffect
        bgWinFlash.snapTo(1f)
        bgWinFlash.animateTo(0f, tween(750))
    }

    // ── Pet reaction triggers ─────────────────────────────────────────────────
    // "round" triggers fire on the small canvas beside the score
    var roundHappyTrigger    by remember { mutableIntStateOf(0) }
    var roundSadTrigger      by remember { mutableIntStateOf(0) }
    var onRoundReactionDone  by remember { mutableStateOf<(() -> Unit)?>(null) }

    // "match" triggers fire on the larger canvas shown at match-end
    var matchHappyTrigger    by remember { mutableIntStateOf(0) }
    var matchSadTrigger      by remember { mutableIntStateOf(0) }
    var onMatchReactionDone  by remember { mutableStateOf<(() -> Unit)?>(null) }

    // ── Hand pop + pulse animations ───────────────────────────────────────────
    val playerHandScale = remember { Animatable(0f) }
    val petHandScale    = remember { Animatable(0f) }

    LaunchedEffect(showReveal) {
        if (!showReveal) {
            playerHandScale.snapTo(0f); petHandScale.snapTo(0f)
            playerHandX.snapTo(1f);     petHandX.snapTo(1f)
            shakeOffset.snapTo(0f);     particleProgress.snapTo(0f)
            showParticles = false
            showConfetti  = false
            winnerPulse.snapTo(1f)
            loserDropY.snapTo(0f);      loserTilt.snapTo(0f); loserAlpha.snapTo(1f)
            wobbleAngle.snapTo(0f)
            resultTextScale.snapTo(0.35f); resultTextAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        playerHandScale.snapTo(1f); petHandScale.snapTo(1f)
        if (reduceMotion) {
            playerHandX.snapTo(0f); petHandX.snapTo(0f)
            val playerWon = roundResult == "You win!"
            val petWon    = roundResult != null && !playerWon && roundResult != "Draw"
            if (playerWon || petWon) { loserAlpha.snapTo(0.45f) }
            resultTextScale.snapTo(1f); resultTextAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        // Slam both hands in from sides simultaneously
        coroutineScope {
            launch { playerHandX.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 850f)) }
            petHandX.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 850f))
        }
        // Impact: haptic + screen shake + particle burst
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        showParticles = true
        particleProgress.snapTo(0f)
        coroutineScope {
            launch { particleProgress.animateTo(1f, tween(650)) }
            launch {
                val steps = listOf(9f to 36L, -9f to 36L, 6f to 30L, -6f to 30L, 3f to 26L, 0f to 0L)
                for ((v, d) in steps) { shakeOffset.snapTo(v); if (d > 0) delay(d) }
            }
        }
        showParticles = false

        // ── Outcome: winner glow/pulse, loser drop/tilt/dim, draw wobble ──────
        val playerWon = roundResult == "You win!"
        val petWon    = roundResult != null && !playerWon && roundResult != "Draw"
        if (playerWon || petWon) {
            coroutineScope {
                launch {
                    winnerPulse.animateTo(1.14f, tween(110))
                    winnerPulse.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 400f))
                }
                launch {
                    delay(80)
                    loserDropY.animateTo(20f, spring(dampingRatio = 0.75f, stiffness = 280f))
                }
                launch {
                    delay(80)
                    loserTilt.animateTo(if (playerWon) 14f else -14f, tween(220))
                }
                launch {
                    delay(80)
                    loserAlpha.animateTo(0.32f, tween(280))
                }
            }
        } else {
            val wobbleSteps = listOf(8f, -8f, 5f, -5f, 0f)
            for ((idx, v) in wobbleSteps.withIndex()) {
                wobbleAngle.animateTo(v, tween(if (idx == 0) 90 else 80))
            }
        }
        // Result text bounce + haptic
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        resultTextScale.snapTo(0.35f)
        resultTextAlpha.snapTo(0f)
        coroutineScope {
            launch { resultTextAlpha.animateTo(1f, tween(80)) }
            resultTextScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 580f))
        }
    }

    // ── Round logic ───────────────────────────────────────────────────────────
    fun resetMatch() {
        playerScore  = 0
        petScore     = 0
        playerChoice = null
        petChoice    = null
        roundResult  = null
        countdown    = null
        showReveal   = false
        showMatchEnd = false
        resolving    = false
        chosenChoice  = null
        showBubble    = false
        showConfetti  = false
        onRoundReactionDone = null
        onMatchReactionDone = null
        scope.launch {
            overlayAlpha.snapTo(0f)
            overlaySpring.snapTo(0f)
        }
    }

    fun playRound(choice: RpsChoice) {
        if (resolving || matchOver) return
        resolving    = true
        chosenChoice = choice
        showReveal   = false
        playerChoice = null
        petChoice    = null
        roundResult  = null
        bubbleText   = listOf("Ready?", "Hehe~", "Too easy!", "Let's go!", "Gotcha!").random()
        showBubble   = true
        val pet = RpsChoice.values().random()
        val dly = { ms: Int -> if (reduceMotion) (ms * 0.55f).toLong() else ms.toLong() }

        scope.launch {
            // Beat helper: haptic pulse on each beat
            suspend fun beat(index: Int, strong: Boolean = false) {
                countdown = index
                haptic.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
            }

            beat(0); delay(dly(500))
            beat(1); delay(dly(500))
            beat(2); delay(dly(460))
            beat(3, strong = true); delay(dly(360))

            showBubble = false
            countdown  = null
            chosenChoice = null

            // Reveal choices + update scores
            playerChoice = choice
            petChoice    = pet
            val playerWonRound = choice.beats(pet)
            val petWonRound    = pet.beats(choice)
            roundResult = when {
                choice == pet      -> "Draw"
                playerWonRound     -> "You win!"
                else               -> "$petNameStr wins!"
            }
            when {
                playerWonRound -> playerScore++
                petWonRound    -> petScore++
            }
            showReveal = true

            // Fire round reaction and wait (or timeout after 2s)
            if (playerWonRound || petWonRound) {
                if (playerWonRound && !reduceMotion) showConfetti = true
                val rd = CompletableDeferred<Unit>()
                onRoundReactionDone = { rd.complete(Unit) }
                if (playerWonRound) roundSadTrigger++ else roundHappyTrigger++
                withTimeoutOrNull(2_000L) { rd.await() }
                onRoundReactionDone = null
            } else {
                // Draw — shrug bubble then breathe
                showBubble = true
                bubbleText = "Again!"
                delay(dly(1_500))
                showBubble = false
            }

            // If this was the final round, show match-end reaction
            val isMatchOver = playerScore >= 2 || petScore >= 2
            if (isMatchOver) {
                AppPreferences.onGameRoundCompleted(context)
                showMatchEnd = true       // switch middle area to match-end pet

                val md = CompletableDeferred<Unit>()
                onMatchReactionDone = { md.complete(Unit) }
                if (playerScore >= 2) matchSadTrigger++ else matchHappyTrigger++
                withTimeoutOrNull(2_500L) { md.await() }
                onMatchReactionDone = null
            }

            resolving = false
        }
    }

    // ── UI ────────────────────────────────────────────────────────────────────
    Box(modifier = Modifier.fillMaxSize()) {
        // Soft white → light-orange gradient backdrop (matches Tic-tac-toe)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFFFE8D9),   // light orange glow at the bottom
                        ),
                    ),
                ),
        )

        // Win flash overlay
        if (bgWinFlash.value > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().background(pipColor(petId).copy(alpha = bgWinFlash.value * 0.22f)))
        }

        // ── Confetti burst (full-screen overlay, drawn on top of everything) ──
        if (showConfetti) {
            val prog = confettiProgress.value
            Canvas(modifier = Modifier.fillMaxSize()) {
                confettiParticles.forEach { p ->
                    val x0 = p[0]; val driftFreq = p[1]; val driftAmp = p[2]
                    val fallSpeed = p[3]; val colorIdx = p[4].toInt(); val szDp = p[5]
                    val y = -0.05f + prog * (fallSpeed + 0.1f)
                    if (y > 1.08f) return@forEach
                    val x = (x0 + sin(prog * driftFreq * PI.toFloat()) * driftAmp).coerceIn(0.01f, 0.99f)
                    val fadeTop  = if (y < 0f) ((y + 0.05f) / 0.05f).coerceIn(0f, 1f) else 1f
                    val fadeBot  = if (prog > 0.78f) (1f - (prog - 0.78f) / 0.22f).coerceAtLeast(0f) else 1f
                    val alpha    = fadeTop * fadeBot
                    val color    = confettiColors[colorIdx % confettiColors.size].copy(alpha = alpha)
                    val sz       = szDp * screenDensity
                    drawRect(
                        color   = color,
                        topLeft = Offset(x * size.width - sz / 2f, y * size.height - sz * 0.3f),
                        size    = Size(sz, sz * 0.55f),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (countdown != null || matchEndReady) Modifier.blur(20.dp) else Modifier)
                .padding(bottom = if (compact) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ── Header ────────────────────────────────────────────────────────
            Row(
                modifier          = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KoalaDark)
                }
                Text(
                    text       = "Rock Paper Scissors",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 22.sp,
                    color      = KoalaDark,
                    modifier   = Modifier.padding(start = 4.dp),
                )
            }

            // ── Player (left) & pet (right) score blocks ─────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = if (compact) 22.dp else 30.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top,
            ) {
                // Player block: name → score paws → avatar (placeholder circle
                // with a profile icon until real profile pics arrive at sign-in)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text       = "You",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 13.sp,
                        color      = KoalaDark.copy(alpha = 0.5f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { i ->
                            PawPip(
                                petId        = petId,
                                filled       = i < playerScore,
                                reduceMotion = reduceMotion,
                                modifier     = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(56.dp))
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .shadow(4.dp, CircleShape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, KoalaDark.copy(alpha = 0.08f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector        = Icons.Filled.Person,
                            contentDescription = "Your profile",
                            tint               = KoalaDark.copy(alpha = 0.55f),
                            modifier           = Modifier.size(64.dp),
                        )
                    }
                }
                // Pet block: mirrored, center-aligned
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text       = petNameStr,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 13.sp,
                        color      = KoalaDark.copy(alpha = 0.5f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { i ->
                            PawPip(
                                petId        = petId,
                                filled       = i < petScore,
                                reduceMotion = reduceMotion,
                                modifier     = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    // Pet canvas lives under its paws — mirrors the player's avatar
                    Box(
                        modifier         = Modifier.size(petLargeSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        RpsPetCanvas(
                            petId        = petId,
                            modifier     = Modifier.fillMaxSize(),
                            anticipate   = countdown != null,
                            happyTrigger = roundHappyTrigger + matchHappyTrigger,
                            onHappyDone  = { onRoundReactionDone?.invoke(); onMatchReactionDone?.invoke() },
                            sadTrigger   = roundSadTrigger + matchSadTrigger,
                            onSadDone    = { onRoundReactionDone?.invoke(); onMatchReactionDone?.invoke() },
                            reduceMotion = reduceMotion,
                        )

                        // Speech bubble — shown while pet is thinking
                        if (showBubble || bubbleAlpha > 0.01f) {
                            SpeechBubble(
                                text     = bubbleText,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 2.dp, top = 4.dp)
                                    .graphicsLayer {
                                        alpha            = bubbleAlpha
                                        scaleX           = bubbleScale
                                        scaleY           = bubbleScale
                                        transformOrigin  = TransformOrigin(1f, 0f)
                                    },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))

            // ── Middle: reveal hands | match-end result ───────────────────────
            Box(
                modifier         = Modifier.weight(1f).fillMaxWidth()
                    .graphicsLayer { translationX = shakeOffset.value * density },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    showReveal && playerChoice != null && petChoice != null -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier            = Modifier.fillMaxWidth().padding(horizontal = 12.dp).align(Alignment.TopCenter).padding(top = if (compact) 8.dp else 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val rPlayerWon = roundResult == "You win!"
                                val rPetWon    = roundResult != null && !rPlayerWon && roundResult != "Draw"
                                val rIsDraw    = roundResult == "Draw"
                                Row(
                                    modifier              = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment     = Alignment.Bottom,
                                ) {
                                    HandDisplay(
                                        choice     = playerChoice!!,
                                        animScale  = playerHandScale.value,
                                        offsetXPx  = -(playerHandX.value * slamDistPx),
                                        pulseScale = if (rPlayerWon) winnerPulse.value else 1f,
                                        dropY      = if (rPetWon) loserDropY.value else 0f,
                                        tilt       = if (rPetWon) -loserTilt.value else 0f,
                                        handAlpha  = if (rPetWon) loserAlpha.value else 1f,
                                        wobble     = if (rIsDraw) wobbleAngle.value else 0f,
                                        size       = handSize,
                                    )
                                    HandDisplay(
                                        choice     = petChoice!!,
                                        animScale  = petHandScale.value,
                                        offsetXPx  = petHandX.value * slamDistPx,
                                        pulseScale = if (rPetWon) winnerPulse.value else 1f,
                                        dropY      = if (rPlayerWon) loserDropY.value else 0f,
                                        tilt       = if (rPlayerWon) loserTilt.value else 0f,
                                        handAlpha  = if (rPlayerWon) loserAlpha.value else 1f,
                                        wobble     = if (rIsDraw) -wobbleAngle.value else 0f,
                                        size       = handSize,
                                    )
                                }
                                Spacer(Modifier.height(if (compact) 18.dp else 26.dp))
                                // At match end the popup announces the result —
                                // don't double up with the round text here.
                                if (!matchOver) {
                                    Text(
                                        text       = roundResult ?: "",
                                        fontFamily = Fredoka,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize   = 26.sp,
                                        color      = KoalaDark,
                                        textAlign  = TextAlign.Center,
                                        modifier   = Modifier.graphicsLayer {
                                            scaleX = resultTextScale.value
                                            scaleY = resultTextScale.value
                                            alpha  = resultTextAlpha.value
                                        },
                                    )
                                }
                            }
                            // Impact particle burst
                            if (showParticles) {
                                val pColor = pipColor(petId)
                                val prog   = particleProgress.value
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cx    = size.width  / 2f
                                    val cy    = size.height * 0.28f
                                    val maxR  = size.minDimension * 0.38f
                                    val alpha = (1f - prog * 1.5f).coerceAtLeast(0f)
                                    particleAngles.forEachIndexed { i, angle ->
                                        val dist   = prog * particleSpeeds[i] * maxR
                                        val px     = cx + cos(angle) * dist
                                        val py     = cy + sin(angle) * dist
                                        val radius = (9f - prog * 6f).coerceAtLeast(1.5f)
                                        val color  = if (i % 2 == 0) pColor.copy(alpha = alpha) else Color.White.copy(alpha = alpha * 0.85f)
                                        drawCircle(color = color, radius = radius, center = Offset(px, py))
                                    }
                                }
                            }
                        }
                    }

                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Bottom: choice buttons (match-end actions live in the popup) ──
            Row(
                modifier              = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = if (compact) 64.dp else 88.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ChoiceButton(choice = RpsChoice.ROCK,     modifier = Modifier.weight(1f), enabled = !resolving, resolving = resolving, reduceMotion = reduceMotion, lifted = chosenChoice == RpsChoice.ROCK     && countdown != null) { playRound(RpsChoice.ROCK) }
                ChoiceButton(choice = RpsChoice.PAPER,    modifier = Modifier.weight(1f), enabled = !resolving, resolving = resolving, reduceMotion = reduceMotion, lifted = chosenChoice == RpsChoice.PAPER    && countdown != null) { playRound(RpsChoice.PAPER) }
                ChoiceButton(choice = RpsChoice.SCISSORS, modifier = Modifier.weight(1f), enabled = !resolving, resolving = resolving, reduceMotion = reduceMotion, lifted = chosenChoice == RpsChoice.SCISSORS && countdown != null) { playRound(RpsChoice.SCISSORS) }
            }
        }

        // ── Countdown overlay: beat text dead-centre on screen, game blurred ──
        if (countdown != null) {
            // Pop-in animation for the beat text (replays on every beat change)
            val beatPop = remember { Animatable(0f) }
            LaunchedEffect(countdown) {
                if (reduceMotion) {
                    beatPop.snapTo(1f)
                } else {
                    beatPop.snapTo(0f)
                    beatPop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 700f))
                }
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text       = beatLabel(countdown ?: 0),
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = if (countdown == 3) (if (compact) 56.sp else 68.sp) else (if (compact) 36.sp else 44.sp),
                    color      = if (countdown == 3) pipColor(petId) else KoalaDark,
                    textAlign  = TextAlign.Center,
                    modifier   = Modifier.graphicsLayer {
                        val p = beatPop.value
                        scaleX = 0.35f + 0.65f * p
                        scaleY = 0.35f + 0.65f * p
                        alpha  = p.coerceIn(0f, 1f)
                    },
                )
            }
        }

        // ── Match-end popup: blurred game behind a scrim + centered card ──────
        if (showMatchEnd) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(   // intercept taps so the board can't be hit while popup is up
                        enabled           = true,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = {},
                    ),
            ) {
                // Scrim — fades in together with the card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = overlayAlpha.value }
                        .background(Color(0xB3FFFFFF)),
                )

                // Match-end card (title + buttons, floats centred over everything)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .graphicsLayer {
                            alpha         = overlayAlpha.value
                            val pop       = overlaySpring.value
                            translationY  = (1f - pop) * 90f * density
                            scaleX        = 0.85f + 0.15f * pop
                            scaleY        = 0.85f + 0.15f * pop
                        },
                ) {
                    val playerWonMatch = playerScore >= 2
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(22.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x26000000), spotColor = Color(0x26000000))
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color.White)
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text       = if (playerWonMatch) "You won the match!" else "$petNameStr won the match!",
                            fontFamily = Fredoka,
                            fontWeight = FontWeight.SemiBold,
                            fontSize   = if (compact) 22.sp else 25.sp,
                            color      = KoalaDark,
                            textAlign  = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            RpsActionButton(
                                label     = "Play again",
                                container = pipColor(petId),   // primary — pet's colour
                                content   = Color.White,
                                modifier  = Modifier.weight(1f),
                                onClick   = { resetMatch() },
                            )
                            RpsActionButton(
                                label     = "Back",
                                container = Color.White,        // secondary — ghost
                                content   = KoalaDark,
                                modifier  = Modifier.weight(1f),
                                onClick   = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Pet canvas dispatcher — reuses existing canvas composables

@Composable
internal fun RpsPetCanvas(
    petId: String,
    modifier: Modifier = Modifier,
    anticipate: Boolean = false,
    happyTrigger: Int = 0,
    onHappyDone: () -> Unit = {},
    sadTrigger: Int = 0,
    onSadDone: () -> Unit = {},
    reduceMotion: Boolean = false,
) {
    when (petId) {
        "otter"    -> OtterCanvas(   modifier = modifier, anticipate = anticipate, happyTrigger = happyTrigger, onHappyDone = onHappyDone, sadTrigger = sadTrigger, onSadDone = onSadDone, reduceMotion = reduceMotion, blinkOnly = true)
        "capybara" -> CapybaraCanvas(modifier = modifier, anticipate = anticipate, happyTrigger = happyTrigger, onHappyDone = onHappyDone, sadTrigger = sadTrigger, onSadDone = onSadDone, reduceMotion = reduceMotion, blinkOnly = true)
        "fox"      -> FoxCanvas(     modifier = modifier, anticipate = anticipate, laughTrigger = happyTrigger, onLaughDone = onHappyDone, sadTrigger = sadTrigger, onSadDone = onSadDone, reduceMotion = reduceMotion, blinkOnly = true)
        else       -> KoalaCanvas(   modifier = modifier, anticipate = anticipate, happyTrigger = happyTrigger, onHappyDone = onHappyDone, sadTrigger = sadTrigger, onSadDone = onSadDone, reduceMotion = reduceMotion, blinkOnly = true)
    }
}

// ─────────────────────────────────────────────────────────────────────────────

// ── Pip helpers ───────────────────────────────────────────────────────────────

internal fun pawDrawableRes(petId: String) = when (petId) {
    "fox"      -> R.drawable.ic_paw_fox
    "otter"    -> R.drawable.ic_paw_otter
    "capybara" -> R.drawable.ic_paw_capybara
    else       -> R.drawable.ic_paw_koala
}

internal fun pipColor(petId: String) = when (petId) {
    "fox"      -> Color(0xFFE8873A)
    "otter"    -> Color(0xFF9A6B4B)
    "capybara" -> Color(0xFFC69A62)
    else       -> Color(0xFF7C8B9E) // koala grey-blue
}

@Composable
private fun PawPip(
    petId: String,
    filled: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(filled) {
        if (filled && !reduceMotion) {
            scale.snapTo(0f)
            scale.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 520f))
        } else {
            scale.snapTo(1f)
        }
    }

    Image(
        painter            = painterResource(pawDrawableRes(petId)),
        contentDescription = null,
        modifier           = modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        colorFilter        = ColorFilter.tint(if (filled) pipColor(petId) else Color(0xFFCDD5DF)),
    )
}

@Composable
private fun HandDisplay(
    choice: RpsChoice,
    animScale: Float,
    offsetXPx: Float = 0f,
    pulseScale: Float = 1f,
    dropY: Float = 0f,
    tilt: Float = 0f,
    handAlpha: Float = 1f,
    wobble: Float = 0f,
    size: Dp,
) {
    Column(
        modifier            = Modifier.graphicsLayer {
            translationX = offsetXPx
            translationY = dropY * density
            rotationZ    = tilt + wobble
            alpha        = handAlpha
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val sc = animScale * pulseScale
        Image(
            painter            = painterResource(choice.drawableRes()),
            contentDescription = choice.label(),
            modifier           = Modifier
                .size(size)
                .graphicsLayer { scaleX = sc; scaleY = sc },
            contentScale       = ContentScale.Fit,
        )
    }
}

// ── Beat rhythm ───────────────────────────────────────────────────────────────

// 12 evenly-spaced angles (every 30°) + staggered speeds for the particle burst
private val particleAngles = List(12) { i -> i * 0.5235988f }   // i * (PI/6)
private val particleSpeeds = List(12) { i -> 0.6f + (i % 4) * 0.15f }

private val confettiColors = listOf(
    Color(0xFFFFD700), Color(0xFFFF6B6B), Color(0xFF90EE90),
    Color(0xFF89CFF0), Color(0xFFFFB347), Color(0xFFE0B4F8),
)

private fun beatLabel(beat: Int) = when (beat) {
    0    -> "Rock"
    1    -> "Paper"
    2    -> "Scissors"
    else -> "SHOOT!"
}

// ── Speech bubble ─────────────────────────────────────────────────────────────

@Composable
private fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Text(
            text       = text,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 12.sp,
            color      = KoalaDark,
            modifier   = Modifier
                .shadow(5.dp, RoundedCornerShape(50), spotColor = Color(0x28000000), ambientColor = Color(0x14000000))
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        )
        // Small tail pointing toward the pet (bottom-left corner)
        Box(
            modifier = Modifier
                .size(9.dp)
                .align(Alignment.BottomStart)
                .graphicsLayer { translationX = 7f * density; translationY = 4f * density; rotationZ = 45f }
                .background(Color.White),
        )
    }
}

// ── Choice button ─────────────────────────────────────────────────────────────

@Composable
private fun ChoiceButton(
    choice: RpsChoice,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    resolving: Boolean = false,
    reduceMotion: Boolean = false,
    lifted: Boolean = false,
    onClick: () -> Unit,
) {
    val (bgColor, borderColor) = when (choice) {
        RpsChoice.ROCK     -> Color(0xFFF5F3F0) to Color(0xFFDDD8D2)
        RpsChoice.PAPER    -> Color(0xFFEDF3FC) to Color(0xFFCCDCF4)
        RpsChoice.SCISSORS -> Color(0xFFFFF1EE) to Color(0xFFFFCFC8)
    }

    // Idle bounce — always running, amplitude gated by resolving/reduceMotion
    val infinite = rememberInfiniteTransition(label = "bounce_${choice.name}")
    val (initV, targV, periodMs) = when (choice) {
        RpsChoice.ROCK     -> Triple(-3.5f,  3.5f, 1600)
        RpsChoice.PAPER    -> Triple( 3.5f, -3.5f, 1920)
        RpsChoice.SCISSORS -> Triple(-3.5f,  3.5f, 2240)
    }
    val rawBounce by infinite.animateFloat(
        initialValue  = initV,
        targetValue   = targV,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "idleY_${choice.name}",
    )
    val bounceAmp by animateFloatAsState(
        targetValue   = if (resolving || reduceMotion) 0f else 1f,
        animationSpec = tween(300),
        label         = "bounceAmp_${choice.name}",
    )
    val liftY by animateFloatAsState(
        targetValue   = if (lifted && !reduceMotion) -14f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 440f),
        label         = "liftY_${choice.name}",
    )
    val liftScale by animateFloatAsState(
        targetValue   = if (lifted && !reduceMotion) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 440f),
        label         = "liftSc_${choice.name}",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressed           by interactionSource.collectIsPressedAsState()
    val pressScale        by animateFloatAsState(
        targetValue   = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "pressScale_${choice.name}",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val sc = pressScale * liftScale
                scaleX = sc; scaleY = sc
                translationY = (rawBounce * bounceAmp + liftY) * density
            }
            .shadow(
                elevation    = if (enabled) 10.dp else 2.dp,
                shape        = RoundedCornerShape(24.dp),
                ambientColor = Color(0x18000000),
                spotColor    = Color(0x18000000),
            )
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) bgColor else bgColor.copy(alpha = 0.55f))
            .border(1.5.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
            .clickable(
                enabled           = enabled,
                interactionSource = interactionSource,
                indication        = null,
                onClick           = onClick,
            )
            .padding(vertical = 16.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter            = painterResource(choice.drawableRes()),
                contentDescription = null,
                modifier           = Modifier.size(52.dp),
                contentScale       = ContentScale.Fit,
                alpha              = if (enabled) 1f else 0.45f,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text       = choice.label(),
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 12.sp,
                color      = if (enabled) KoalaDark else KoalaDark.copy(alpha = 0.35f),
            )
        }
    }
}

@Composable
private fun RpsActionButton(
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .clickable(
                enabled           = true,
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            )
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text       = label,
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 17.sp,
            color      = content,
            textAlign  = TextAlign.Center,
        )
    }
}
