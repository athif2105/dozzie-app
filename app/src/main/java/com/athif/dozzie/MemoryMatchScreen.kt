package com.athif.dozzie

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────
// Memory match — flip cards to find the 8 pairs (4×4 board). The player picks
// a mode at the start:
//   • Solo       — beat the clock; the pet cheers you on from the side
//   • VS the pet — classic turn rules: find a pair, keep the turn
// Card faces reuse the cute food icons that already ship with the app.
// Layout mirrors TicTacToeScreen: pet (small) on top, board in the middle,
// end-of-game as a popup card over a blur.

private val CARD_FACES = listOf(
    R.drawable.ic_food_koala_eucalyptus,
    R.drawable.ic_food_koala_gum_blossom,
    R.drawable.ic_food_fox_berries,
    R.drawable.ic_food_fox_egg,
    R.drawable.ic_food_fox_mouse,
    R.drawable.ic_food_otter_crab,
    R.drawable.ic_food_otter_fish,
    R.drawable.ic_food_capybara_watermelon,
)

private fun fmtTime(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

// Timer-hurry red — same as whack-a-mole's AlertRed
private val TimeTightRed = Color(0xFFE85D4A)

// Confetti palette — same as RPS
private val confettiColors = listOf(
    Color(0xFFFFD700), Color(0xFFFF6B6B), Color(0xFF90EE90),
    Color(0xFF89CFF0), Color(0xFFFFB347), Color(0xFFE0B4F8),
)

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MemoryMatchScreen(navController: NavController) {
    val context    = LocalContext.current
    val scope      = rememberCoroutineScope()
    val haptic     = LocalHapticFeedback.current
    val petId      by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val petNameStr = petName(petId)
    val accent     = pipColor(petId)
    val compact    = LocalConfiguration.current.screenHeightDp < 680
    val screenDensity = LocalDensity.current.density
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val dly = { ms: Int -> if (reduceMotion) (ms * 0.55f).toLong() else ms.toLong() }

    // ── Game state ───────────────────────────────────────────────────────────
    var mode        by remember { mutableStateOf<String?>(null) }   // "solo" | "vs"
    var faces       by remember { mutableStateOf((CARD_FACES + CARD_FACES).shuffled()) }
    var flipped     by remember { mutableStateOf(setOf<Int>()) }    // face-up, unresolved
    var matched     by remember { mutableStateOf(setOf<Int>()) }
    var matchedPlayer by remember { mutableStateOf(setOf<Int>()) }   // pairs found by the player
    var firstPick   by remember { mutableStateOf(-1) }
    var resolving   by remember { mutableStateOf(false) }
    var playerTurn  by remember { mutableStateOf(true) }
    var playerPairs by remember { mutableIntStateOf(0) }
    var petPairs    by remember { mutableIntStateOf(0) }
    var moves       by remember { mutableIntStateOf(0) }
    var elapsedSec  by remember { mutableIntStateOf(0) }
    var timerRunning by remember { mutableStateOf(false) }
    var showEnd     by remember { mutableStateOf(false) }
    var endTitle    by remember { mutableStateOf("") }
    var soloTimeLimit by remember { mutableStateOf<Int?>(null) }   // picked after Solo (60/120 s)

    // VS mode only: whose turn it is, announced SHOOT-style over a blurred board
    var turnBanner  by remember { mutableStateOf<String?>(null) }
    val bannerAlpha = remember { Animatable(0f) }
    val bannerPop   = remember { Animatable(0f) }

    // Confetti burst on a player victory — same system as RPS
    var showConfetti by remember { mutableStateOf(false) }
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

    var showBubble by remember { mutableStateOf(false) }
    var bubbleText by remember { mutableStateOf("") }

    // Pet reaction triggers — same pattern as TTT/RPS
    var happyTrigger   by remember { mutableIntStateOf(0) }
    var sadTrigger     by remember { mutableIntStateOf(0) }
    var onReactionDone by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Pet's memory: every face-up card (either player's) is remembered here
    val seen = remember { mutableStateMapOf<Int, Int>() }

    // Popup entrance: scrim/card fade + springy card pop
    val overlayAlpha  = remember { Animatable(0f) }
    val overlaySpring = remember { Animatable(0f) }

    // petTurn is mutually recursive with resolvePair (pair found → go again),
    // so it lives in a var that resolvePair reads at call time.
    var petTurn: (() -> Unit)? = null

    /** SHOOT-style turn announcement: big centred text over the blurred board (VS only). */
    fun showTurnBanner(text: String, then: (() -> Unit)? = null) {
        scope.launch {
            // Snap to invisible first so a new beat never flashes at full alpha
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
            delay(dly(900))
            turnBanner = null
            then?.invoke()
        }
    }

    fun finishGame(timeUp: Boolean = false) {
        resolving = true
        timerRunning = false
        endTitle = when {
            timeUp                 -> "Time's up!"
            mode == "solo"         -> "You found them all!"
            playerPairs > petPairs -> "You won!"
            petPairs > playerPairs -> "$petNameStr won!"
            else                   -> "It's a tie!"
        }
        scope.launch {
            // Pet reaction before the popup — same pacing as TTT
            val celebrate = !timeUp && (mode == "solo" || petPairs > playerPairs)
            val sulk      = !timeUp && mode == "vs" && playerPairs > petPairs
            if (celebrate || sulk) {
                val reaction = CompletableDeferred<Unit>()
                onReactionDone = { reaction.complete(Unit) }
                if (celebrate) happyTrigger++ else sadTrigger++
                withTimeoutOrNull(2_000L) { reaction.await() }
                onReactionDone = null
            } else {
                delay(dly(600))
            }

            // Mood reward: +0.05 per completed game (capped 5/hour in AppPreferences)
            AppPreferences.onGameRoundCompleted(context)

            // Confetti for a big win — VS player-win or solo all-pairs finish.
            // Skip on reduce motion.
            if (!timeUp && (mode == "solo" || (mode == "vs" && playerPairs > petPairs)) && !reduceMotion) showConfetti = true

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

    /** Pet picks two face-down cards. It remembers cards it has seen, but not perfectly. */
    fun petPicks(): List<Int> {
        val faceDown = (0 until 16).filter { it !in matched }
        // A remembered pair of face-down cards?
        val memoryPair = seen.entries
            .filter { it.key in faceDown }
            .groupBy({ it.value }) { it.key }
            .values
            .firstOrNull { it.size >= 2 }
        if (memoryPair != null && Random.nextFloat() < 0.6f) {
            return memoryPair.take(2).shuffled()
        }
        val first = faceDown.random()
        // Does the pet remember where the matching card is?
        val known = seen.entries.firstOrNull {
            it.key != first && it.key in faceDown && it.value == faces[first]
        }?.key
        if (known != null && Random.nextFloat() < 0.7f) return listOf(first, known)
        return listOf(first, (faceDown - first).random())
    }

    fun resolvePair(a: Int, b: Int) {
        if (showEnd) return   // game already finished (e.g. time ran out mid-flip)
        if (faces[a] == faces[b]) {
            matched = matched + a + b
            flipped = emptySet()
            firstPick = -1
            when {
                mode == "solo" -> { moves++; happyTrigger++; matchedPlayer = matchedPlayer + a + b }   // pet cheers you on
                playerTurn     -> { playerPairs++; sadTrigger++; matchedPlayer = matchedPlayer + a + b } // pet sulks when you score
                else           -> { petPairs++; happyTrigger++ }     // pet celebrates its own
            }
            if (matched.size == 16) {
                finishGame()
            } else if (mode == "vs" && !playerTurn) {
                // Pet found a pair — it keeps the turn (classic rules)
                scope.launch { delay(dly(400)); showTurnBanner("$petNameStr's turn!") { petTurn?.invoke() } }
            } else if (mode == "vs") {
                // You found a pair — you go again
                showTurnBanner("Your turn!") { resolving = false }
            } else {
                resolving = false
            }
        } else {
            // Miss — let the second card sink in, then flip both back down
            scope.launch {
                delay(dly(750))
                flipped = emptySet()
                firstPick = -1
                if (mode == "solo") {
                    moves++
                    sadTrigger++
                    resolving = false
                } else if (playerTurn) {
                    playerTurn = false
                    showTurnBanner("$petNameStr's turn!") { petTurn?.invoke() }
                } else {
                    playerTurn = true
                    showTurnBanner("Your turn!") { resolving = false }
                }
            }
        }
    }

    petTurn = {
        playerTurn = false
        resolving = true
        scope.launch {
            // Pet "thinks", then flips two cards
            showBubble = true
            bubbleText = listOf("Hmm…", "Thinking…", "Ooh!", "I got this!").random()
            delay(dly(850 + Random.nextInt(450)))
            showBubble = false
            val picks = petPicks()
            flipped = setOf(picks[0])
            seen[picks[0]] = faces[picks[0]]
            delay(dly(850))
            flipped = flipped + picks[1]
            seen[picks[1]] = faces[picks[1]]
            delay(dly(800))
            resolvePair(picks[0], picks[1])
        }
    }

    fun onCardTap(i: Int) {
        if (mode == null || resolving || showEnd) return
        if (mode == "solo" && soloTimeLimit == null) return   // time mode not picked yet
        if (mode == "vs" && !playerTurn) return
        if (flipped.contains(i) || matched.contains(i)) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        seen[i] = faces[i]
        if (firstPick < 0) {
            firstPick = i
            flipped = setOf(i)
        } else {
            flipped = flipped + i
            resolving = true
            scope.launch { delay(dly(350)); resolvePair(firstPick, i) }
        }
    }

    fun chooseMode(m: String) {
        mode = m
        soloTimeLimit = null
        faces = (CARD_FACES + CARD_FACES).shuffled()
        flipped = emptySet()
        matched = emptySet()
        matchedPlayer = emptySet()
        firstPick = -1
        resolving = false
        playerTurn = true
        playerPairs = 0
        petPairs = 0
        moves = 0
        elapsedSec = 0
        timerRunning = false
        seen.clear()
        showEnd = false
        showConfetti = false
        showBubble = false
        scope.launch {
            overlayAlpha.snapTo(0f)
            overlaySpring.snapTo(0f)
        }
        if (m == "vs") showTurnBanner("Your turn!")   // you always open in VS mode
    }

    /** Solo: pick a time limit, run the 3·2·1·GO! countdown, then start the clock. */
    fun selectTime(seconds: Int) {
        soloTimeLimit = seconds
        showTurnBanner("3") {
            showTurnBanner("2") {
                showTurnBanner("1") {
                    showTurnBanner("GO!") { timerRunning = true }
                }
            }
        }
    }

    // ── Solo timer (counts down from the picked limit) ───────────────────────
    LaunchedEffect(timerRunning) {
        if (!timerRunning) return@LaunchedEffect
        while (true) {
            delay(1_000)
            elapsedSec++
            val limit = soloTimeLimit
            if (mode == "solo" && limit != null && elapsedSec >= limit) {
                timerRunning = false
                finishGame(timeUp = true)
            }
        }
    }

    // ── UI ───────────────────────────────────────────────────────────────────
    Box(modifier = Modifier.fillMaxSize()) {
        // Soft white → light-orange gradient backdrop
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
                    text       = "Memory match",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 22.sp,
                    color      = KoalaDark,
                    modifier   = Modifier.padding(start = 4.dp),
                )
            }

            Spacer(Modifier.height(if (compact) 6.dp else 14.dp))

            // ── Small pet canvas + thinking bubble ───────────────────────────
            Box(
                modifier         = Modifier.size(if (compact) 152.dp else 192.dp),
                contentAlignment = Alignment.Center,
            ) {
                RpsPetCanvas(
                    petId        = petId,
                    modifier     = Modifier.fillMaxSize(),
                    happyTrigger = happyTrigger,
                    onHappyDone  = { onReactionDone?.invoke() },
                    sadTrigger   = sadTrigger,
                    onSadDone    = { onReactionDone?.invoke() },
                    reduceMotion = reduceMotion,
                )
                if (showBubble) {
                    Bubble(
                        text     = bubbleText,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp, top = 2.dp),
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

            // ── Score / stats row ────────────────────────────────────────────
            Box(
                modifier         = Modifier.fillMaxWidth().height(if (compact) 28.dp else 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (mode == "solo") {
                    val remaining = ((soloTimeLimit ?: 0) - elapsedSec).coerceAtLeast(0)
                    // Final 10 seconds — the clock turns red and pulses, like
                    // whack-a-mole's timer pill, to say "hurry up!"
                    val timeTight = soloTimeLimit != null && remaining <= 10
                    val pulse = rememberInfiniteTransition(label = "timerPulse")
                    val pulseV by pulse.animateFloat(
                        initialValue  = 0.55f,
                        targetValue   = 1f,
                        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
                        label         = "timerPulseV",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Text(
                            text       = "Time ${fmtTime(remaining)}",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 15.sp,
                            color      = if (timeTight) TimeTightRed else MutedText,
                            modifier   = Modifier.graphicsLayer {
                                if (timeTight && !reduceMotion) {
                                    val s = 1f + 0.06f * pulseV
                                    scaleX = s
                                    scaleY = s
                                }
                            },
                        )
                        Text(
                            text       = "Moves $moves",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 15.sp,
                            color      = MutedText,
                        )
                    }
                } else if (mode == "vs") {
                    Row(
                        modifier              = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text       = "You $playerPairs",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 18.sp,
                            color      = if (playerTurn) accent else MutedText,
                        )
                        Text(
                            text       = "$petPairs $petNameStr",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 18.sp,
                            color      = if (!playerTurn) accent else MutedText,
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))

            // ── Board (4×4) ──────────────────────────────────────────────────
            BoxWithConstraints(
                modifier         = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val boardDp = (if (maxWidth < maxHeight) maxWidth else maxHeight) - (if (compact) 16.dp else 24.dp)
                Box(
                    modifier = Modifier
                        .size(boardDp)
                        .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White)
                        .padding(if (compact) 6.dp else 8.dp),
                ) {
                    Column(
                        modifier            = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                    ) {
                        for (row in 0 until 4) {
                            Row(
                                modifier              = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                            ) {
                                for (col in 0 until 4) {
                                    val idx = row * 4 + col
                                    MemoryCard(
                                        faceRes      = faces[idx],
                                        revealed     = matched.contains(idx) || flipped.contains(idx),
                                        matchedColor = if (matched.contains(idx)) {
                                            if (matchedPlayer.contains(idx)) KoalaDark else accent
                                        } else null,
                                        accent       = accent,
                                        petId        = petId,
                                        reduceMotion = reduceMotion,
                                        modifier     = Modifier.weight(1f).aspectRatio(1f),
                                        onClick      = { onCardTap(idx) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

            // ── Turn indicator — solo only (VS announces turns with the banner)
            if (mode == "solo") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (compact) 20.dp else 26.dp)
                        .height(if (compact) 34.dp else 42.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text       = "Find all 8 pairs!",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 15.sp,
                        color      = MutedText,
                        textAlign  = TextAlign.Center,
                    )
                }
            }
        }

        // ── Mode-choice popup: solo or VS before the game starts ──────────────
        if (mode == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(   // intercept taps so the board can't be hit
                        enabled           = true,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = {},
                    ),
            ) {
                // Scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3FFFFFF)),
                )

                // Choice card — same style as the TTT mark-choice card
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .shadow(22.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x26000000), spotColor = Color(0x26000000))
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White)
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text       = "How do you want to play?",
                        fontFamily = Fredoka,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = if (compact) 20.sp else 23.sp,
                        color      = KoalaDark,
                        textAlign  = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ModeChoiceCard(
                            label  = "Solo",
                            isSolo = true,
                            accent = accent,
                            petId  = petId,
                            modifier = Modifier.weight(1f),
                            onClick  = { chooseMode("solo") },
                        )
                        ModeChoiceCard(
                            label  = "With $petNameStr",
                            isSolo = false,
                            accent = accent,
                            petId  = petId,
                            modifier = Modifier.weight(1f),
                            onClick  = { chooseMode("vs") },
                        )
                    }
                }
            }
        }

        // ── Time-mode popup: pick the solo clock before the countdown ─────────
        if (mode == "solo" && soloTimeLimit == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(   // intercept taps so the board can't be hit
                        enabled           = true,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = {},
                    ),
            ) {
                // Scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3FFFFFF)),
                )

                // Choice card — same style as the mode-choice card
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .shadow(22.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x26000000), spotColor = Color(0x26000000))
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White)
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text       = "How much time?",
                        fontFamily = Fredoka,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = if (compact) 20.sp else 23.sp,
                        color      = KoalaDark,
                        textAlign  = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ModeChoiceCard(
                            label    = "1 minute",
                            isSolo   = true,
                            accent   = accent,
                            petId    = petId,
                            iconTint = KoalaDark,
                            modifier = Modifier.weight(1f),
                            onClick  = { selectTime(60) },
                        )
                        ModeChoiceCard(
                            label    = "2 minutes",
                            isSolo   = true,
                            accent   = accent,
                            petId    = petId,
                            iconTint = accent,
                            modifier = Modifier.weight(1f),
                            onClick  = { selectTime(120) },
                        )
                    }
                }
            }
        }

        // ── End popup: blurred game behind a scrim + centered card ───────────
        if (showEnd) {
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

                // End card (title + buttons, floats centred over everything)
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
                                container = accent,      // primary — pet's colour
                                content   = Color.White,
                                modifier  = Modifier.weight(1f),
                                onClick   = { mode?.let { chooseMode(it) } },
                            )
                            ActionButton(
                                label     = "Back",
                                container = Color.White, // secondary — ghost
                                content   = KoalaDark,
                                modifier  = Modifier.weight(1f),
                                onClick   = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        // ── Turn banner: SHOOT-style announcement over the blurred board ─────
        if (turnBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(   // intercept taps while the banner is up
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
                    color      = if (turnBanner == "GO!" || turnBanner?.endsWith("'s turn!") == true) accent else KoalaDark,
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
// Local helpers

/** One memory card with a scale-based 3D-style flip. */
@Composable
private fun MemoryCard(
    faceRes: Int,
    revealed: Boolean,
    matchedColor: Color?,   // null = not matched; else border colour by owner (player/pet)
    accent: Color,
    petId: String,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // Flip: 0 = back showing, 1 = face showing (scaleX collapses at the halfway point)
    val flip = remember { Animatable(if (revealed) 1f else 0f) }
    LaunchedEffect(revealed) {
        if (reduceMotion) {
            flip.snapTo(if (revealed) 1f else 0f)
            return@LaunchedEffect
        }
        flip.animateTo(if (revealed) 1f else 0f, tween(if (revealed) 280 else 240))
    }
    // Matched pulse: quick grow then springy settle
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(matchedColor != null) {
        if (matchedColor != null && !reduceMotion) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(130))
            pulse.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 380f))
        }
    }
    val showFace  = flip.value >= 0.5f
    val flipScale = abs(cos(flip.value * PI)).toFloat().coerceAtLeast(0.02f)
    val pulseScale = 1f + 0.12f * pulse.value

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = flipScale * pulseScale
                scaleY = pulseScale
            }
            .shadow(3.dp, RoundedCornerShape(14.dp), ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
            .clip(RoundedCornerShape(14.dp))
            .background(if (showFace) Color.White else accent.copy(alpha = 0.14f))
            .border(
                if (matchedColor != null) 2.dp else 1.dp,
                matchedColor ?: KoalaDark.copy(alpha = 0.10f),
                RoundedCornerShape(14.dp),
            )
            .clickable(
                enabled           = true,
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showFace) {
            Image(
                painter            = painterResource(faceRes),
                contentDescription = null,
                modifier           = Modifier.fillMaxSize().padding(6.dp),
                contentScale       = ContentScale.Fit,
            )
        } else {
            Image(
                painter            = painterResource(pawDrawableRes(petId)),
                contentDescription = null,
                modifier           = Modifier.size(if (LocalConfiguration.current.screenHeightDp < 680) 26.dp else 32.dp),
                contentScale       = ContentScale.Fit,
                colorFilter        = ColorFilter.tint(accent),
            )
        }
    }
}

/** Tappable card choosing the game mode, used in the mode-choice popup. */
@Composable
private fun ModeChoiceCard(
    label: String,
    isSolo: Boolean,
    accent: Color,
    petId: String,
    modifier: Modifier = Modifier,
    iconTint: Color = KoalaDark,   // timer glyph colour (1 min vs 2 min cards)
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(120.dp)
            .shadow(6.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, KoalaDark.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .clickable(
                enabled           = true,
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (isSolo) {
            // Little timer glyph
            Canvas(modifier = Modifier.size(48.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.width * 0.36f
                val w = size.width * 0.085f
                drawCircle(color = iconTint, radius = r, center = c, style = Stroke(width = w, cap = StrokeCap.Round))
                drawLine(iconTint, c, Offset(c.x, c.y - r * 0.62f), strokeWidth = w, cap = StrokeCap.Round)
                drawLine(iconTint, c, Offset(c.x + r * 0.62f, c.y), strokeWidth = w, cap = StrokeCap.Round)
            }
        } else {
            Image(
                painter            = painterResource(pawDrawableRes(petId)),
                contentDescription = null,
                modifier           = Modifier.size(48.dp),
                contentScale       = ContentScale.Fit,
                colorFilter        = ColorFilter.tint(accent),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text       = label,
            fontFamily = Fredoka,
            fontWeight = FontWeight.Medium,
            fontSize   = 16.sp,
            color      = KoalaDark,
            textAlign  = TextAlign.Center,
        )
    }
}

@Composable
private fun Bubble(text: String, modifier: Modifier = Modifier) {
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
    }
}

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
