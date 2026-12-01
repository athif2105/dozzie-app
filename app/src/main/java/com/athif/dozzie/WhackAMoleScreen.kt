package com.athif.dozzie

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────
// Whack-a-mole — 45-second frantic round on a 3×3 grassy field.
//   • Bugs pop out of dirt holes — bonk them!  ×10
//   • Gold bugs are rare                        ×30
//   • The pet peeks out sometimes — DON'T bonk! −30 & streak reset
//   • Combo: every 3 consecutive bonks raises the multiplier (cap ×5)
//   • Escalation: score milestones make critters faster, up to 3 at once
// All juice is real animation craft — squash & stretch, dust puffs, solid
// burst dots, floating score chips, screen shake. No glow, no bloom, ever.

private const val ROUND_SECONDS  = 45
private const val PET_PENALTY    = 30
private const val LEVEL_STEP     = 150   // score per difficulty level

// Palette (flat, crafted)
private val GrassLight  = Color(0xFF9BCB82)
private val GrassDark   = Color(0xFF8CBF75)
private val GrassBlade  = Color(0xFF6FA65A)
private val HoleRim     = Color(0xFF8A6A48)
private val HoleInner   = Color(0xFF453122)
private val HoleInnerHi = Color(0xFF382818)
private val DustColor   = Color(0xFFC9A87B)
private val BugRed      = Color(0xFFE85D4A)
private val CreamStar   = Color(0xFFFBE3B0)
private val GoldBody    = Color(0xFFF3B93F)
private val GoldDark    = Color(0xFFD19A28)
private val MoleBrown   = Color(0xFF8A6248)
private val MoleDark    = Color(0xFF6E4A34)
private val MoleCream   = Color(0xFFC9A27B)
private val EarPink     = Color(0xFFE8879B)
private val Blush       = Color(0xFFE8A08C)
private val DarkInk     = Color(0xFF3E362C)
private val AlertRed    = Color(0xFFE85D4A)

private const val KIND_MOLE = 1
private const val KIND_GOLD = 2
private const val KIND_PET  = 3

/** Per-hole mutable state, read by the draw phase. */
private class HoleState {
    var kind by mutableStateOf(0)          // 0 empty / bug / gold / pet
    var rise by mutableStateOf(0f)         // 0 hidden … 1 fully out
    var squash by mutableStateOf(0f)       // bonk squash 0..1
    var burstGen by mutableIntStateOf(0)   // increments on every bonk
    var burstP by mutableStateOf(0f)       // burst progress, 0 = idle
    var burstColor by mutableStateOf(BugRed)
    var gen by mutableIntStateOf(0)        // pop generation (invalidates animations)
}

/** Floating score chip rising from a hole (white pill, colored text). */
private class ChipState(
    val id: Int,
    val cell: Int,          // hole index it belongs to (for stacking)
    val fx: Float,          // board-relative 0..1
    val fy: Float,
    val text: String,
    val color: Color,
) {
    var p by mutableStateOf(0f)            // 0..1 lifetime progress
}

private fun fmtTime(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

/** Flat-cute four-point star path for impact sparks. */
private fun starPath(cx: Float, cy: Float, r: Float, rot: Float): Path {
    val path = Path()
    for (i in 0 until 8) {
        val ang = rot + i * (PI.toFloat() / 4f)
        val rad = if (i % 2 == 0) r else r * 0.38f
        val x = cx + cos(ang) * rad
        val y = cy + sin(ang) * rad
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Frame-driven rise/sink animation that aborts when the hole's generation changes. */
private suspend fun animRise(h: HoleState, gen: Int, from: Float, to: Float, ms: Long) {
    val t0 = withFrameNanos { it }
    while (true) {
        val now = withFrameNanos { it }
        if (h.gen != gen) return
        val t = ((now - t0) / (ms * 1_000_000f)).coerceIn(0f, 1f)
        h.rise = from + (to - from) * FastOutSlowInEasing.transform(t)
        if (t >= 1f) return
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun WhackAMoleScreen(navController: NavController) {
    val context    = LocalContext.current
    val scope      = rememberCoroutineScope()
    val haptic     = LocalHapticFeedback.current
    val petId      by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val accent     = pipColor(petId)
    val bestScore  by AppPreferences.whackBest(context).collectAsState(initial = 0)
    val compact    = LocalConfiguration.current.screenHeightDp < 680
    val reduceMotion = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
    }
    val dly = { ms: Int -> if (reduceMotion) (ms * 0.55f).toLong() else ms.toLong() }

    // ── Game state ───────────────────────────────────────────────────────────
    val holes = remember { List(9) { HoleState() } }
    val chips = remember { mutableStateListOf<ChipState>() }

    var playing   by remember { mutableStateOf(false) }
    var score     by remember { mutableIntStateOf(0) }
    var secLeft   by remember { mutableIntStateOf(ROUND_SECONDS) }
    var comboHits by remember { mutableIntStateOf(0) }
    var petActive by remember { mutableStateOf(false) }
    var boardPx   by remember { mutableFloatStateOf(0f) }   // board width in px, for chip placement
    var boardHp   by remember { mutableFloatStateOf(0f) }   // board height in px
    val chipIdCounter = remember { mutableIntStateOf(0) }

    // Hype cheer — big word popping over the board after streak milestones
    var cheerText  by remember { mutableStateOf<String?>(null) }
    var cheerColor by remember { mutableStateOf(Color.White) }
    var cheerId    by remember { mutableIntStateOf(0) }
    var cheerP     by remember { mutableFloatStateOf(0f) }

    var showEnd  by remember { mutableStateOf(false) }
    var endTitle by remember { mutableStateOf("") }

    // Pet reaction triggers — same pattern as RPS
    var happyTrigger     by remember { mutableIntStateOf(0) }
    var onReactionDone   by remember { mutableStateOf<(() -> Unit)?>(null) }

    val multiplier = min(5, 1 + comboHits / 3)
    val level      = 1 + score / LEVEL_STEP

    // Countdown / hype banner — same system as Memory match
    var turnBanner  by remember { mutableStateOf<String?>(null) }
    val bannerAlpha = remember { Animatable(0f) }
    val bannerPop   = remember { Animatable(0f) }

    // Confetti behind the popup card on a new best
    var showConfetti by remember { mutableStateOf(false) }
    val confettiProgress = remember { Animatable(0f) }
    val screenDensity = androidx.compose.ui.platform.LocalDensity.current.density
    val confettiParticles = remember {
        List(40) { i -> floatArrayOf(
            (i / 40f + (i % 7) * 0.03f) % 1f,
            2.5f + (i % 5) * 0.6f,
            0.025f + (i % 4) * 0.012f,
            0.45f + (i % 7) * 0.08f,
            (i % 6).toFloat(),
            6f + (i % 5) * 2.5f,
        ) }
    }
    LaunchedEffect(showConfetti) {
        if (!showConfetti) { confettiProgress.snapTo(0f); return@LaunchedEffect }
        confettiProgress.snapTo(0f)
        confettiProgress.animateTo(1f, tween(2200, easing = LinearEasing))
        showConfetti = false
    }

    // End popup entrance
    val overlayAlpha  = remember { Animatable(0f) }
    val overlaySpring = remember { Animatable(0f) }

    // Multiplier badge pop
    val multPop = remember { Animatable(1f) }
    LaunchedEffect(multiplier) {
        if (multiplier <= 1) { multPop.snapTo(1f); return@LaunchedEffect }
        multPop.snapTo(0f)
        if (reduceMotion) multPop.snapTo(1f)
        else multPop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 480f))
    }

    // Cheer lifetime driver — pop in, wobble, rise, fade out
    LaunchedEffect(cheerId) {
        if (cheerId == 0) return@LaunchedEffect
        cheerP = 0f
        val t0 = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val t = ((now - t0) / 900_000_000f).coerceIn(0f, 1f)
            cheerP = t
            if (t >= 1f) break
        }
        cheerText = null
    }

    // Screen shake — offset driven by an eased progress, no glow
    val shakeP = remember { Animatable(1f) }
    fun shake() {
        if (reduceMotion) return
        scope.launch {
            shakeP.snapTo(0f)
            shakeP.animateTo(1f, tween(380, easing = LinearEasing))
        }
    }

    /** SHOOT-style banner: big centred text over the blurred board. */
    fun showBanner(text: String, ms: Int = 750, then: (() -> Unit)? = null) {
        scope.launch {
            if (reduceMotion) {
                bannerAlpha.snapTo(1f)
                bannerPop.snapTo(1f)
            } else {
                bannerAlpha.snapTo(0f)
                bannerPop.snapTo(0f)
            }
            turnBanner = text
            if (!reduceMotion) {
                launch { bannerAlpha.animateTo(1f, tween(160, easing = FastOutSlowInEasing)) }
                launch { bannerPop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 500f)) }
            }
            delay(dly(ms))
            turnBanner = null
            then?.invoke()
        }
    }

    /** Floating "+10" style chip above the whacked hole — stacks if one is already there. */
    fun addChip(index: Int, text: String, color: Color) {
        if (reduceMotion) return
        val col = index % 3
        val row = index / 3
        // Chip sits just above the mole's head: hole centre is 0.28·m from the
        // cell bottom, the mole's head top is another ~0.42·m up.
        val cellW = boardPx / 3f
        val cellH = boardHp / 3f
        val cm    = min(cellW, cellH)
        val f     = if (cellH > 0f) (cellH - 0.70f * cm) / cellH else 0.34f
        // Stack: each chip already alive at this hole pushes the new one a slot higher
        val stack = chips.count { it.cell == index }
        val chip = ChipState(
            id    = chipIdCounter.intValue++,
            cell  = index,
            fx    = (col + 0.5f) / 3f,
            fy    = (row + f) / 3f - stack * 0.065f,
            text  = text,
            color = color,
        )
        chips.add(chip)
    }

    fun startBurst(h: HoleState, color: Color) {
        h.burstColor = color
        h.burstGen++
    }

    /** Streak-based hype word — first at 5 consecutive hits, then every 3 more. */
    fun maybeCheer() {
        if (reduceMotion) return
        if (!(comboHits == 5 || (comboHits > 5 && (comboHits - 5) % 3 == 0))) return
        val tier = when {
            comboHits >= 14 -> 3
            comboHits >= 11 -> 2
            comboHits >= 8  -> 1
            else            -> 0
        }
        val words = when (tier) {
            3    -> listOf("UNREAL!", "LEGENDARY!", "UNSTOPPABLE!")
            2    -> listOf("Spectacular!", "Incredible!", "Fantastic!")
            1    -> listOf("Awesome!", "Amazing!", "Radical!")
            else -> listOf("Nice!", "Great!", "Sweet!")
        }
        cheerText  = words[Random.nextInt(words.size)]
        cheerColor = when (tier) {
            3    -> GoldBody
            2    -> accent
            else -> Color.White
        }
        cheerId++
    }

    /** Tap on a hole — the core bonk. */
    fun bonk(index: Int) {
        if (!playing || showEnd) return
        val h = holes[index]
        if (h.kind == 0 || h.squash > 0f || h.rise < 0.15f) return
        val kind = h.kind

        if (kind == KIND_PET) {
            // Oh no — bonked the pet. Penalty + streak gone + shake.
            h.gen++                                  // invalidate the pop coroutine's animations
            score = (score - PET_PENALTY).coerceAtLeast(0)
            comboHits = 0
            shake()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            addChip(index, "-$PET_PENALTY", AlertRed)
            val myGen = h.gen
            scope.launch {
                h.squash = 0f
                animRise(h, myGen, h.rise, 0f, 90L)
                h.kind = 0
                h.rise = 0f
            }
        } else {
            h.gen++                                  // invalidate the pop coroutine's animations
            comboHits++
            val gained = (if (kind == KIND_GOLD) 30 else 10) * multiplier
            score += gained
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val chipColor = if (kind == KIND_GOLD) Color(0xFFC98A18) else KoalaDark
            addChip(index, "+$gained", chipColor)
            startBurst(h, if (kind == KIND_GOLD) GoldBody else CreamStar)
            // Multiplier milestone — celebrate with a chip + mini shake
            if (comboHits % 3 == 0 && multiplier > 1) {
                addChip(index, "×$multiplier!", accent)
                shake()
            }
            maybeCheer()
            val myGen = h.gen
            scope.launch {
                // Hitstop — a tiny freeze at impact sells the hit
                delay(dly(40))
                if (h.gen != myGen) return@launch

                // Squash: wide + short, anchored at the hole rim
                val t0 = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    if (h.gen != myGen) return@launch
                    val t = ((now - t0) / (90f * 1_000_000f)).coerceIn(0f, 1f)
                    h.squash = FastOutSlowInEasing.transform(t)
                    if (t >= 1f) break
                }

                // Sink back down, releasing the squash with a stretch
                launch { animRise(h, myGen, h.rise, 0f, 130L) }
                val t1 = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    if (h.gen != myGen) return@launch
                    val t = ((now - t1) / (130f * 1_000_000f)).coerceIn(0f, 1f)
                    h.squash = 1f - FastOutSlowInEasing.transform(t)
                    if (t >= 1f) break
                }
                h.kind = 0
                h.rise = 0f
                h.squash = 0f
            }
        }
    }

    /** Spawn one critter out of a free hole. */
    fun launchPop(h: HoleState) {
        if (h.kind != 0) return
        var kind = KIND_MOLE
        val r = Random.nextFloat()
        if (r < 0.14f && !petActive) {
            kind = KIND_PET
            petActive = true
        } else if (r < 0.22f) {
            kind = KIND_GOLD
        }
        h.kind = kind
        val myGen = ++h.gen
        val upMs = dly((1000 - min(5, level - 1) * 85).coerceAtLeast(520).toInt())
        val riseMs = dly(130)
        val sinkMs = dly(150)
        scope.launch {
            try {
                animRise(h, myGen, 0f, 1f, riseMs)
                if (h.gen != myGen) return@launch
                delay(upMs)
                if (h.gen != myGen) return@launch
                if (h.kind != 0) {
                    if (kind != KIND_PET) comboHits = 0        // escaped — streak gone
                    animRise(h, myGen, h.rise, 0f, sinkMs)
                }
            } finally {
                if (h.gen == myGen) {
                    h.kind = 0
                    h.rise = 0f
                    h.squash = 0f
                }
                if (kind == KIND_PET) petActive = false
            }
        }
    }

    /** Spawn pass: pick a free hole, difficulty scales pace + concurrency. */
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        while (isActive) {
            val lvl = 1 + score / LEVEL_STEP
            val maxConc = 1 + (if (lvl >= 3) 1 else 0) + (if (lvl >= 6) 1 else 0)
            val free = holes.filter { it.kind == 0 }
            if (free.isNotEmpty() && free.size > 9 - maxConc) {
                launchPop(free[Random.nextInt(free.size)])
            }
            val interval = (780 - min(5, lvl - 1) * 75).coerceAtLeast(420).toLong()
            delay(dly(interval.toInt()))
            // Higher levels sneak a second critter mid-interval
            if (lvl >= 3) {
                delay(dly((interval / 2).toInt()))
                val free2 = holes.filter { it.kind == 0 }
                if (free2.isNotEmpty() && free2.size > 9 - maxConc) {
                    launchPop(free2[Random.nextInt(free2.size)])
                }
            }
        }
    }

    fun startRound() {
        score = 0
        comboHits = 0
        secLeft = ROUND_SECONDS
        showEnd = false
        showConfetti = false
        petActive = false
        chips.clear()
        cheerText = null
        holes.forEach {
            it.gen++
            it.kind = 0
            it.rise = 0f
            it.squash = 0f
            it.burstGen = 0
            it.burstP = 0f
        }
        scope.launch {
            overlayAlpha.snapTo(0f)
            overlaySpring.snapTo(0f)
        }
        showBanner("3") {
            showBanner("2") {
                showBanner("1") {
                    showBanner("GO!") { playing = true }
                }
            }
        }
    }

    fun endRound() {
        playing = false
        scope.launch {
            // Let whatever is up sink away while the pet reacts
            holes.forEach { h ->
                if (h.kind != 0 && h.squash == 0f) {
                    val g = ++h.gen
                    launch { animRise(h, g, h.rise, 0f, 140L) }
                    // kind stays set: with rise = 0 the critter is fully below the
                    // clip line (invisible), and startRound resets everything.
                }
            }
            // Happy squint only if a pet peek is actually on screen — otherwise
            // nothing can call the callback, so skip the wait entirely.
            if (holes.any { it.kind == KIND_PET }) {
                val reaction = CompletableDeferred<Unit>()
                onReactionDone = { reaction.complete(Unit) }
                happyTrigger++
                withTimeoutOrNull(2_000L) { reaction.await() }
                onReactionDone = null
            }

            // Mood reward: +0.05 per completed round (capped 5/hour in AppPreferences)
            AppPreferences.onGameRoundCompleted(context)

            val prevBest = AppPreferences.whackBest(context).first()
            val s = score
            val isBest = s > prevBest
            if (isBest) AppPreferences.setWhackBest(context, s)
            endTitle = if (isBest) "New best — $s!" else "You scored $s!"

            if (isBest && !reduceMotion) showConfetti = true

            showEnd = true
            if (reduceMotion) {
                overlayAlpha.snapTo(1f)
                overlaySpring.snapTo(1f)
            } else {
                launch { overlayAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
                launch { overlaySpring.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 360f)) }
            }
        }
    }

    // ── Round timer ──────────────────────────────────────────────────────────
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        while (secLeft > 0) {
            delay(1_000)
            secLeft--
        }
        // Freeze the round (no more spawns, no more bonks) and announce the
        // buzzer before the score card appears — so time-out never feels sudden.
        // Lingers a full 1.4s so everyone reads it.
        playing = false
        showBanner("Time's up!", ms = 1400) { endRound() }
    }

    LaunchedEffect(Unit) { startRound() }

    // ── UI ───────────────────────────────────────────────────────────────────
    Box(modifier = Modifier.fillMaxSize()) {
        // Soft white → light-grass backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(Color.White, Color(0xFFEAF5E3)),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (showEnd || turnBanner != null) Modifier.blur(20.dp) else Modifier)
                .padding(bottom = if (compact) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ── Header ───────────────────────────────────────────────────────
            Row(
                modifier          = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KoalaDark)
                }
                Text(
                    text       = "Whack-a-mole",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 22.sp,
                    color      = KoalaDark,
                    modifier   = Modifier.padding(start = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                // Timer pill — pulses red in the final 10 seconds
                val timeTight = secLeft <= 10
                val pulse = rememberInfiniteTransition(label = "timerPulse")
                val pulseV by pulse.animateFloat(
                    initialValue = 0.55f,
                    targetValue  = 1f,
                    animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
                    label = "timerPulseV",
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (timeTight) AlertRed.copy(alpha = 0.14f) else Color(0x0F2E3642))
                        .border(1.dp, if (timeTight) AlertRed.copy(alpha = 0.3f) else KoalaDark.copy(alpha = 0.15f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .graphicsLayer {
                            if (timeTight && !reduceMotion) {
                                scaleX = 1f + 0.06f * pulseV
                                scaleY = 1f + 0.06f * pulseV
                            }
                        },
                ) {
                    Text(
                        text       = fmtTime(secLeft),
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 15.sp,
                        color      = if (timeTight) AlertRed else KoalaDark,
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

            // ── Stats row: score · multiplier · best ─────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text       = "Score",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Medium,
                        fontSize   = 12.sp,
                        color      = MutedText,
                    )
                    Text(
                        text       = "$score",
                        fontFamily = Fredoka,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 26.sp,
                        color      = KoalaDark,
                    )
                }
                // Multiplier badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (multiplier > 1) accent else KoalaDark.copy(alpha = 0.07f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .graphicsLayer {
                            val p = multPop.value
                            scaleX = 0.6f + 0.4f * p
                            scaleY = 0.6f + 0.4f * p
                        },
                ) {
                    Text(
                        text       = "×$multiplier",
                        fontFamily = Fredoka,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 16.sp,
                        color      = if (multiplier > 1) Color.White else MutedText,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text       = "Best",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Medium,
                        fontSize   = 12.sp,
                        color      = MutedText,
                    )
                    Text(
                        text       = "$bestScore",
                        fontFamily = Fredoka,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 20.sp,
                        color      = MutedText,
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

            // ── Grassy board — fills the screen width and all remaining height ─
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = (if (compact) 10 else 14).dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { boardPx = it.width.toFloat(); boardHp = it.height.toFloat() }
                        .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                        .clip(RoundedCornerShape(28.dp))
                        .background(GrassLight)
                        .graphicsLayer {
                            val p = shakeP.value
                            val decay = 1f - p
                            translationX = sin(p * PI.toFloat() * 3f) * 9f * decay * density
                            translationY = sin(p * PI.toFloat() * 5f) * 4f * decay * density
                        },
                ) {
                    // Mow stripes — flat two-tone grass bands
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val band = size.height / 6f
                        for (i in 0..5) {
                            if (i % 2 == 1) {
                                drawRect(
                                    color   = GrassDark,
                                    topLeft = Offset(0f, i * band),
                                    size    = Size(size.width, band),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize().padding((if (compact) 8 else 12).dp),
                    ) {
                        for (row in 0..2) {
                            Row(modifier = Modifier.weight(1f)) {
                                for (col in 0..2) {
                                    val idx = row * 3 + col
                                    HoleCell(
                                        h              = holes[idx],
                                        petId          = petId,
                                        accent         = accent,
                                        reduceMotion   = reduceMotion,
                                        happyTrigger   = happyTrigger,
                                        onReactionDone = { onReactionDone?.invoke() },
                                        modifier       = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clickable(
                                                enabled           = true,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication        = null,
                                            ) { bonk(idx) },
                                    )
                                }
                            }
                        }
                    }

                    // Floating score chips
                    Box(modifier = Modifier.fillMaxSize()) {
                        chips.forEach { c ->
                            LaunchedEffect(c.id) {
                                val t0 = withFrameNanos { it }
                                while (true) {
                                    val now = withFrameNanos { it }
                                    val t = ((now - t0) / 750_000_000f).coerceIn(0f, 1f)
                                    c.p = t
                                    if (t >= 1f) break
                                }
                                chips.removeAll { it.id == c.id }
                            }
                            // White pill — same style as the pet's speech bubbles
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .absoluteOffset {
                                        val rise = 1f - (1f - c.p) * (1f - c.p) * (1f - c.p)   // ease-out cubic
                                        IntOffset(
                                            ((c.fx - 0.5f) * boardPx).roundToInt(),
                                            // fy is measured against the board's HEIGHT, so the
                                            // vertical terms must use boardHp (not boardPx).
                                            (((c.fy - 0.5f) * boardHp) - boardHp * 0.085f * rise).roundToInt(),
                                        )
                                    }
                                    .graphicsLayer {
                                        // easeOutBack pop-in — overshoots then settles
                                        val pop = min(1f, c.p / 0.22f)
                                        val c1  = 1.70158f
                                        val c3  = c1 + 1f
                                        val tb  = pop - 1f
                                        val back = 1f + c3 * tb * tb * tb + c1 * tb * tb
                                        val rise = 1f - (1f - c.p) * (1f - c.p) * (1f - c.p)
                                        scaleX  = back
                                        scaleY  = back
                                        rotationZ = if (c.id % 2 == 0) -3f * (1f - rise) else 3f * (1f - rise)
                                        alpha = if (c.p < 0.65f) 1f else ((1f - c.p) / 0.35f).coerceIn(0f, 1f)
                                    }
                                    .shadow(5.dp, RoundedCornerShape(50), spotColor = Color(0x28000000), ambientColor = Color(0x14000000))
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White),
                            ) {
                                Text(
                                    text       = c.text,
                                    fontFamily = Fredoka,
                                    fontWeight = FontWeight.Bold,
                                    fontSize   = if (compact) 18.sp else 20.sp,
                                    color      = c.color,
                                    modifier   = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    // Hype cheer word — streak milestone, big pop + wobble + drift
                    if (cheerText != null) {
                        Text(
                            text       = cheerText ?: "",
                            fontFamily = Fredoka,
                            fontWeight = FontWeight.Bold,
                            fontSize   = if (compact) 30.sp else 36.sp,
                            color      = cheerColor,
                            style      = androidx.compose.ui.text.TextStyle(
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color  = Color(0x59000000),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 8f,
                                ),
                            ),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer {
                                    val p   = cheerP
                                    val pop = min(1f, p / 0.16f)
                                    val c1  = 1.70158f
                                    val c3  = c1 + 1f
                                    val tb  = pop - 1f
                                    val back = 1f + c3 * tb * tb * tb + c1 * tb * tb
                                    scaleX  = 0.4f + 0.6f * back
                                    scaleY  = 0.4f + 0.6f * back
                                    rotationZ = -5f + sin(p * PI.toFloat() * 2f) * 2.5f * (1f - p)
                                    alpha = when {
                                        p < 0.08f -> p / 0.08f
                                        p > 0.72f -> ((1f - p) / 0.28f).coerceIn(0f, 1f)
                                        else      -> 1f
                                    }
                                    translationY = -size.height * 0.035f *
                                        (1f - (1f - p) * (1f - p) * (1f - p))
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        }

        // ── End popup: blurred game behind a scrim + centered card ───────────
        if (showEnd) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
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

                // Confetti — falls behind the popup card, above the scrim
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

                // End card (title + buttons)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .graphicsLayer {
                            alpha        = overlayAlpha.value
                            val pop      = overlaySpring.value
                            translationY = (1f - pop) * 90f * density
                            scaleX       = 0.85f + 0.15f * pop
                            scaleY       = 0.85f + 0.15f * pop
                        },
                ) {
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
                            text       = endTitle,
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
                            ActionButton(
                                label     = "Play again",
                                container = accent,
                                content   = Color.White,
                                modifier  = Modifier.weight(1f),
                                onClick   = { startRound() },
                            )
                            ActionButton(
                                label     = "Back",
                                container = Color.White,
                                content   = KoalaDark,
                                modifier  = Modifier.weight(1f),
                                onClick   = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        // ── Countdown banner over the blurred board ──────────────────────────
        if (turnBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        enabled           = true,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = {},
                    ),
            ) {
                Text(
                    text       = turnBanner ?: "",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = if (compact) 44.sp else 52.sp,
                    color      = when (turnBanner) {
                        "GO!"        -> accent
                        "Time's up!" -> AlertRed
                        else         -> KoalaDark
                    },
                    textAlign  = TextAlign.Center,
                    modifier   = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            alpha  = bannerAlpha.value
                            val p  = bannerPop.value
                            scaleX = 0.35f + 0.65f * p
                            scaleY = 0.35f + 0.65f * p
                        },
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// One hole of the 3×3 grid, built in three clean layers:
//   1. hole back (dark interior behind the critter)
//   2. clipped critter rising out of the hole's centre line
//   3. front lip + whack effects (in front of the critter)

@Composable
private fun HoleCell(
    h: HoleState,
    petId: String,
    accent: Color,
    reduceMotion: Boolean,
    happyTrigger: Int,
    onReactionDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val w    = maxWidth
        val ch   = maxHeight
        val m    = if (w < ch) w else ch        // cell's smaller dimension = scale unit
        val cyDp = ch - m * 0.28f               // hole centre, anchored near the cell's bottom

        // ── Layer 1: hole back (behind the critter) ──────────────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val W  = size.width
            val m2 = min(size.width, size.height)
            val cx = W / 2f
            val cy = size.height - m2 * 0.28f
            val rx = m2 * 0.33f
            val ry = m2 * 0.125f
            drawOval(HoleRim,   topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))
            drawOval(HoleInner, topLeft = Offset(cx - rx * 0.88f, cy - ry * 0.78f), size = Size(rx * 1.76f, ry * 1.56f))
            // upper inner shadow for depth
            clipRect(left = cx - rx, top = cy - ry, right = cx + rx, bottom = cy) {
                drawOval(HoleInnerHi, topLeft = Offset(cx - rx * 0.88f, cy - ry * 0.78f), size = Size(rx * 1.76f, ry * 1.56f))
            }
            // Grass blades BEHIND the critter
            val bladeW = m2 * 0.022f
            drawLine(GrassBlade, Offset(cx - rx * 0.55f, cy - ry * 1.15f), Offset(cx - rx * 0.75f, cy - ry * 1.75f), bladeW, StrokeCap.Round)
            drawLine(GrassBlade, Offset(cx - rx * 0.35f, cy - ry * 1.20f), Offset(cx - rx * 0.42f, cy - ry * 1.85f), bladeW, StrokeCap.Round)
            drawLine(GrassBlade, Offset(cx + rx * 0.50f, cy - ry * 1.10f), Offset(cx + rx * 0.72f, cy - ry * 1.70f), bladeW, StrokeCap.Round)
        }

        // ── Layer 2: critter, clipped at the hole's centre line ──────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cyDp)
                .align(Alignment.TopCenter)
                .clipToBounds(),
        ) {
            if (h.kind != 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(m * (if (h.kind == KIND_PET) 0.64f else 0.68f))
                        .graphicsLayer {
                            // Rise out of the hole; at full rise the bottom edge
                            // sits a sliver BELOW the clip line so the critter
                            // is visibly cut by the hole's interior.
                            val sinkIn = 0.02f
                            translationY = (1f - h.rise) * size.height * 1.12f + sinkIn * size.height
                            // Bonk squash & stretch — opposing axes, bottom-anchored
                            val sq = h.squash
                            scaleX = 1f + 0.35f * sq
                            scaleY = 1f - 0.48f * sq
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when (h.kind) {
                        KIND_MOLE -> MoleCanvas(h = h, gold = false, modifier = Modifier.fillMaxSize())
                        KIND_GOLD -> MoleCanvas(h = h, gold = true,  modifier = Modifier.fillMaxSize())
                        KIND_PET  -> PetPeekCanvas(
                            petId        = petId,
                            happyTrigger = happyTrigger,
                            onHappyDone  = onReactionDone,
                            modifier     = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        // ── Layer 3: front lip + whack effects, drawn OVER the critter ───────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val W  = size.width
            val m2 = min(size.width, size.height)
            val cx = W / 2f
            val cy = size.height - m2 * 0.28f
            val rx = m2 * 0.33f
            val ry = m2 * 0.125f

            // Front lip: the lower half of the hole's interior + rim arc,
            // redrawn over the critter's bottom sliver so it sits *inside*.
            clipRect(left = cx - rx, top = cy - 1f, right = cx + rx, bottom = cy + ry + 2f) {
                drawOval(HoleInner, topLeft = Offset(cx - rx * 0.88f, cy - ry * 0.78f), size = Size(rx * 1.76f, ry * 1.56f))
            }
            drawArc(
                color      = HoleRim,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter  = false,
                topLeft    = Offset(cx - rx, cy - ry),
                size       = Size(rx * 2f, ry * 2f),
                style      = Stroke(width = m2 * 0.035f, cap = StrokeCap.Round),
            )

            // ── Whack effects: comic impact ring + star sparks + dust ────────
            val p = h.burstP
            if (p > 0f && h.burstGen > 0) {
                // Comic impact ring — expands fast, thins out, gone early
                val ringP = min(1f, p / 0.55f)
                if (ringP < 1f) {
                    drawCircle(
                        color  = Color.White.copy(alpha = 1f - ringP),
                        radius = m2 * (0.10f + 0.26f * ringP),
                        center = Offset(cx, cy - m2 * 0.04f),
                        style  = Stroke(width = m2 * 0.05f * (1f - ringP * 0.55f)),
                    )
                }
                // Four-point star sparks flying out, spinning, upward-biased
                val ease = 1f - (1f - p) * (1f - p) * (1f - p)
                val fade = if (p < 0.6f) 1f else ((1f - p) / 0.4f).coerceIn(0f, 1f)
                for (i in 0..4) {
                    val ang  = -PI.toFloat() / 2f + (i - 2) * (PI.toFloat() / 3.4f) + h.burstGen * 0.9f
                    val dist = m2 * (0.16f + 0.30f * ease)
                    val sx   = cx + cos(ang) * dist
                    val sy   = cy - m2 * 0.06f + sin(ang) * dist * 0.72f
                    val sr   = m2 * 0.052f * (1f - p * 0.45f)
                    val col  = if (i % 2 == 0) h.burstColor else Color.White
                    drawPath(
                        path  = starPath(sx, sy, sr, p * 2.4f + i * 1.3f),
                        color = col.copy(alpha = fade),
                    )
                }
                // Dust puffs kicked up at the rim
                val dustA = ((1f - p) * 0.55f).coerceIn(0f, 1f)
                listOf(
                    Offset(cx - rx * 0.85f, cy),
                    Offset(cx + rx * 0.85f, cy),
                    Offset(cx, cy + ry * 0.85f),
                ).forEach { c0 ->
                    drawCircle(
                        color  = DustColor.copy(alpha = dustA),
                        radius = m2 * (0.05f + 0.09f * p),
                        center = Offset(c0.x + sin(p * PI.toFloat() * 2f) * m2 * 0.01f, c0.y - p * m2 * 0.035f),
                    )
                }
            }
        }

        // Burst progress driver
        LaunchedEffect(h.burstGen) {
            if (h.burstGen == 0) return@LaunchedEffect
            if (reduceMotion) {
                h.burstP = 0f
                return@LaunchedEffect
            }
            h.burstP = 0f
            val t0 = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val t = ((now - t0) / 360_000_000f).coerceIn(0f, 1f)
                h.burstP = t
                if (t >= 1f) break
            }
            h.burstP = 0f
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// The mole: a chunky flat-cute brown blob with ears, muzzle, pink nose,
// paws on the rim — and a dizzy ×-eyed face for the instant after a whack.

@Composable
private fun MoleCanvas(
    h: HoleState,
    gold: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val s     = size.width
        val cx    = s / 2f
        val body  = if (gold) GoldBody  else MoleBrown
        val dark  = if (gold) GoldDark  else MoleDark
        val cream = if (gold) CreamStar else MoleCream

        // Ears (drawn first so the body overlaps their base)
        drawCircle(dark,   s * 0.085f, Offset(cx - s * 0.215f, s * 0.385f))
        drawCircle(dark,   s * 0.085f, Offset(cx + s * 0.215f, s * 0.385f))
        drawCircle(EarPink, s * 0.040f, Offset(cx - s * 0.215f, s * 0.385f))
        drawCircle(EarPink, s * 0.040f, Offset(cx + s * 0.215f, s * 0.385f))

        // Body
        drawCircle(body, s * 0.30f, Offset(cx, s * 0.68f))

        // Hit flash — brief bright overlay at the instant of impact
        val flash = (1f - h.squash * 2.4f).coerceIn(0f, 1f)
        if (flash > 0f) {
            drawCircle(Color.White.copy(alpha = flash * 0.65f), s * 0.30f, Offset(cx, s * 0.68f))
        }

        // Belly
        drawOval(cream, topLeft = Offset(cx - s * 0.155f, s * 0.655f), size = Size(s * 0.31f, s * 0.28f))

        // Paws gripping the rim
        drawCircle(cream, s * 0.062f, Offset(cx - s * 0.245f, s * 0.94f))
        drawCircle(cream, s * 0.062f, Offset(cx + s * 0.245f, s * 0.94f))

        // Muzzle + nose
        drawOval(cream, topLeft = Offset(cx - s * 0.135f, s * 0.615f), size = Size(s * 0.27f, s * 0.20f))
        drawCircle(EarPink, s * 0.048f, Offset(cx, s * 0.665f))

        // Eyes — beady dots, or dizzy ×-es right after a whack
        val inkW = s * 0.028f
        if (h.squash > 0.35f) {
            val ey = s * 0.575f
            val ex = s * 0.115f
            val e  = s * 0.035f
            drawLine(DarkInk, Offset(cx - ex - e, ey - e), Offset(cx - ex + e, ey + e), inkW, StrokeCap.Round)
            drawLine(DarkInk, Offset(cx - ex + e, ey - e), Offset(cx - ex - e, ey + e), inkW, StrokeCap.Round)
            drawLine(DarkInk, Offset(cx + ex - e, ey - e), Offset(cx + ex + e, ey + e), inkW, StrokeCap.Round)
            drawLine(DarkInk, Offset(cx + ex + e, ey - e), Offset(cx + ex - e, ey + e), inkW, StrokeCap.Round)
            // little "o" mouth
            drawCircle(DarkInk.copy(alpha = 0.8f), s * 0.030f, Offset(cx, s * 0.755f), style = Stroke(width = inkW))
        } else {
            drawCircle(DarkInk, s * 0.034f, Offset(cx - s * 0.115f, s * 0.575f))
            drawCircle(DarkInk, s * 0.034f, Offset(cx + s * 0.115f, s * 0.575f))
        }

        // Blush cheeks
        drawCircle(Blush.copy(alpha = 0.55f), s * 0.050f, Offset(cx - s * 0.21f, s * 0.655f))
        drawCircle(Blush.copy(alpha = 0.55f), s * 0.050f, Offset(cx + s * 0.21f, s * 0.655f))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Local helpers

private val confettiColors = listOf(
    Color(0xFFFFD700), Color(0xFFFF6B6B), Color(0xFF90EE90),
    Color(0xFF89CFF0), Color(0xFFFFB347), Color(0xFFE0B4F8),
)

@Composable
private fun ActionButton(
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
