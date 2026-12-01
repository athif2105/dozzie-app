package com.athif.dozzie

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.sin
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────
// Tic-tac-toe — the player picks their mark (X or O) at the start; X always
// moves first (classic rule), so choosing O means the pet opens the game.
// Your marks render in dark ink, the pet's in its accent colour.
// Layout mirrors RockPaperScissorsScreen: pet (small) on top, board in the
// middle, indicator at the bottom, result as a popup card over a blur.

private const val EMPTY  = 0
private const val MARK_X = 1
private const val MARK_O = 2

private val WIN_LINES = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),   // rows
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),   // columns
    listOf(0, 4, 8), listOf(2, 4, 6),                    // diagonals
)

/** Returns (winner mark, winning line) or (EMPTY, null) if no winner yet. */
private fun winnerOf(board: IntArray): Pair<Int, List<Int>?> {
    for (line in WIN_LINES) {
        val v = board[line[0]]
        if (v != EMPTY && line.all { board[it] == v }) return v to line
    }
    return EMPTY to null
}

/**
 * Beatable-but-not-dumb pet AI:
 * 1. Win if it can, 2. block the player's win, 3. take centre,
 * 4. take a corner, 5. random open square.
 */
private fun petMove(board: IntArray, petMark: Int, playerMark: Int): Int {
    fun findWin(mark: Int): Int? {
        for (i in 0..8) if (board[i] == EMPTY) {
            board[i] = mark
            val (w, _) = winnerOf(board)
            board[i] = EMPTY
            if (w == mark) return i
        }
        return null
    }
    findWin(petMark)?.let { return it }
    findWin(playerMark)?.let { return it }
    // Opening move: mix it up — ~50/50 between the strong center and a corner
    val isEmpty = board.all { it == EMPTY }
    if (board[4] == EMPTY && (!isEmpty || Random.nextBoolean())) return 4
    val corners = listOf(0, 2, 6, 8).filter { board[it] == EMPTY }
    if (corners.isNotEmpty()) return corners.random()
    val open = (0..8).filter { board[it] == EMPTY }
    return if (open.isNotEmpty()) open.random() else -1
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun TicTacToeScreen(navController: NavController) {
    val context    = LocalContext.current
    val scope      = rememberCoroutineScope()
    val haptic     = LocalHapticFeedback.current
    val petId      by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val petNameStr = petName(petId)
    val accent     = pipColor(petId)
    val compact    = LocalConfiguration.current.screenHeightDp < 680
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val dly = { ms: Int -> if (reduceMotion) (ms * 0.55f).toLong() else ms.toLong() }

    // ── Game state ───────────────────────────────────────────────────────────
    var board       by remember { mutableStateOf(IntArray(9)) }
    var winnerLine  by remember { mutableStateOf<List<Int>?>(null) }
    var winnerMark  by remember { mutableStateOf(EMPTY) }         // whose line it is (colors the sweep)
    var result      by remember { mutableStateOf<String?>(null) }
    var playerMark  by remember { mutableStateOf<Int?>(null) }   // chosen at start
    var playerTurn  by remember { mutableStateOf(true) }
    var resolving   by remember { mutableStateOf(false) }
    var showResult  by remember { mutableStateOf(false) }

    var showBubble  by remember { mutableStateOf(false) }
    var bubbleText  by remember { mutableStateOf("") }

    // Pet reaction triggers — same pattern as RPS
    var happyTrigger     by remember { mutableIntStateOf(0) }
    var sadTrigger       by remember { mutableIntStateOf(0) }
    var onReactionDone   by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Per-cell mark pop-in animation (observable map → recomposes on add)
    val markAnims = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val winLineProgress = remember { Animatable(0f) }

    // Confetti burst behind the result card on a player win — same system as RPS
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

    // Popup entrance: scrim/card fade + springy card pop (can overshoot)
    val overlayAlpha  = remember { Animatable(0f) }
    val overlaySpring = remember { Animatable(0f) }

    fun finishGame(finalWinner: Int, line: List<Int>?) {
        val pm = playerMark ?: MARK_X
        resolving = true
        result = when (finalWinner) {
            EMPTY -> "It's a draw!"
            else  -> if (finalWinner == pm) "You win!" else "$petNameStr wins!"
        }
        if (finalWinner != EMPTY && finalWinner == pm && !reduceMotion) showConfetti = true
        scope.launch {
            if (finalWinner != EMPTY && line != null) {
                winnerLine = line
                winnerMark = finalWinner
                if (reduceMotion) winLineProgress.snapTo(1f)   // full line instantly
                else winLineProgress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            }
            // Pet reaction — wait for the canvas animation (or timeout)
            if (finalWinner != EMPTY) {
                val reaction = CompletableDeferred<Unit>()
                onReactionDone = { reaction.complete(Unit) }
                // Pet celebrates its own win, sulks when you win (same as RPS)
                if (finalWinner != pm) happyTrigger++ else sadTrigger++
                withTimeoutOrNull(2_000L) { reaction.await() }
                onReactionDone = null
            } else {
                // Draw — speech bubble, no reaction animation
                showBubble = true
                bubbleText = "Again!"
                delay(dly(1_200))
                showBubble = false
            }

            // Mood reward: +0.05 per completed game (capped 5/hour in AppPreferences)
            AppPreferences.onGameRoundCompleted(context)

            showResult = true
            if (reduceMotion) {
                overlayAlpha.snapTo(1f)
                overlaySpring.snapTo(1f)
            } else {
                launch { overlayAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
                launch { overlaySpring.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 360f)) }
            }
        }
    }

    fun petTurn() {
        val pm      = playerMark ?: MARK_X
        val petMark = if (pm == MARK_X) MARK_O else MARK_X
        playerTurn = false
        resolving  = true
        scope.launch {
            // Pet "thinks", then moves
            showBubble = true
            bubbleText = listOf("Hmm…", "Thinking…", "Ooh!", "Nice move!").random()
            delay(dly(900 + Random.nextInt(500)))
            showBubble = false
            val mv = petMove(board.copyOf(), petMark, pm)
            if (mv >= 0) {
                board = board.copyOf().also { it[mv] = petMark }
                markAnims[mv] = Animatable(0f)
                markAnims[mv]?.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f))
            }
            val (w, line) = winnerOf(board)
            when {
                w == petMark               -> finishGame(w, line)
                board.none { it == EMPTY } -> finishGame(EMPTY, null)
                else                       -> { playerTurn = true; resolving = false }
            }
        }
    }

    fun startGame() {
        val pm = playerMark ?: MARK_X
        board      = IntArray(9)
        winnerLine = null
        winnerMark = EMPTY
        result     = null
        showResult = false
        resolving  = false
        showBubble = false
        showConfetti = false
        playerTurn = pm == MARK_X          // X always moves first
        markAnims.clear()
        scope.launch {
            winLineProgress.snapTo(0f)
            overlayAlpha.snapTo(0f)
            overlaySpring.snapTo(0f)
        }
        if (pm != MARK_X) petTurn()        // pet opens when playing X
    }

    fun chooseMark(mark: Int) {
        playerMark = mark
        startGame()
    }

    fun onCellTap(i: Int) {
        val pm = playerMark ?: return
        if (resolving || result != null || !playerTurn) return
        if (board[i] != EMPTY) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        board = board.copyOf().also { it[i] = pm }
        markAnims[i] = Animatable(0f)
        scope.launch { markAnims[i]?.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f)) }

        val (w, line) = winnerOf(board)
        when {
            w == pm                    -> finishGame(w, line)
            board.none { it == EMPTY } -> finishGame(EMPTY, null)
            else                       -> petTurn()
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
                .then(if (showResult || playerMark == null) Modifier.blur(20.dp) else Modifier)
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
                    text       = "Tic-tac-toe",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 22.sp,
                    color      = KoalaDark,
                    modifier   = Modifier.padding(start = 4.dp),
                )
            }

            // Nudge the content down a touch (starting from the pet) so the
            // area below the board doesn't feel so gappy.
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

            // ── Board ────────────────────────────────────────────────────────
            BoxWithConstraints(
                modifier         = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val boardDp = (if (maxWidth < maxHeight) maxWidth else maxHeight) - (if (compact) 16.dp else 24.dp)
                val pm = playerMark ?: MARK_X
                Box(
                    modifier = Modifier
                        .size(boardDp)
                        .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White)
                        .semantics {
                            contentDescription =
                                "Tic-tac-toe board. You play as ${if (pm == MARK_X) "X" else "O"}, $petNameStr plays ${if (pm == MARK_X) "O" else "X"}."
                        }
                        .pointerInput(board, playerTurn, resolving, result, playerMark) {
                            detectTapGestures { offset ->
                                val cellPx = size.width / 3f
                                val col = (offset.x / cellPx).toInt().coerceIn(0, 2)
                                val row = (offset.y / cellPx).toInt().coerceIn(0, 2)
                                onCellTap(row * 3 + col)
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell   = size.width / 3f
                        val lineW  = cell * 0.055f
                        val gridColor = KoalaDark.copy(alpha = 0.14f)

                        // Grid lines (4 lines, inset from edges)
                        val edge = cell * 0.08f
                        for (i in 1..2) {
                            drawLine(gridColor, Offset(cell * i, edge), Offset(cell * i, size.height - edge), strokeWidth = lineW, cap = StrokeCap.Round)
                            drawLine(gridColor, Offset(edge, cell * i), Offset(size.width - edge, cell * i), strokeWidth = lineW, cap = StrokeCap.Round)
                        }

                        // Marks — shape by mark, colour by owner
                        board.forEachIndexed { idx, v ->
                            if (v == EMPTY) return@forEachIndexed
                            val cx = cell * (idx % 3) + cell / 2f
                            val cy = cell * (idx / 3) + cell / 2f
                            val p    = markAnims[idx]?.value ?: 1f
                            val half = cell * 0.22f * p
                            val color = if (v == pm) KoalaDark else accent
                            if (v == MARK_X) {
                                drawLine(color, Offset(cx - half, cy - half), Offset(cx + half, cy + half), strokeWidth = lineW * 1.6f, cap = StrokeCap.Round)
                                drawLine(color, Offset(cx - half, cy + half), Offset(cx + half, cy - half), strokeWidth = lineW * 1.6f, cap = StrokeCap.Round)
                            } else {
                                drawCircle(color = color, radius = half, center = Offset(cx, cy), style = Stroke(width = lineW * 1.6f))
                            }
                        }

                        // Winning-line sweep — in the WINNER's colour
                        winnerLine?.let { line ->
                            val p = winLineProgress.value
                            val a = line.first(); val b = line.last()
                            val x1 = cell * (a % 3) + cell / 2f
                            val y1 = cell * (a / 3) + cell / 2f
                            val x2 = cell * (b % 3) + cell / 2f
                            val y2 = cell * (b / 3) + cell / 2f
                            val lineColor = if (winnerMark == pm) KoalaDark else accent
                            drawLine(
                                color       = lineColor.copy(alpha = 0.55f),
                                start       = Offset(x1, y1),
                                end         = Offset(x1 + (x2 - x1) * p, y1 + (y2 - y1) * p),
                                strokeWidth = lineW * 2.4f,
                                cap         = StrokeCap.Round,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

            // ── Turn indicator ───────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (compact) 20.dp else 26.dp)
                    .height(if (compact) 34.dp else 42.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text       = if (playerTurn) "Tap a square!" else "$petNameStr is thinking…",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 15.sp,
                    color      = MutedText,
                    textAlign  = TextAlign.Center,
                )
            }
        }

        // ── Mark-choice popup: pick X or O before the game starts ─────────────
        if (playerMark == null) {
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

                // Choice card — same style as the result card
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
                        text       = "You play as…",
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
                        MarkChoiceCard(
                            isX      = true,   // X moves first
                            ring     = KoalaDark,
                            modifier = Modifier.weight(1f),
                            onClick  = { chooseMark(MARK_X) },
                        )
                        MarkChoiceCard(
                            isX      = false,
                            ring     = accent,
                            modifier = Modifier.weight(1f),
                            onClick  = { chooseMark(MARK_O) },
                        )
                    }
                }
            }
        }

        // ── Result popup: blurred game behind a scrim + centered card ─────────
        if (result != null && playerMark != null) {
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
                            val sz       = szDp * density
                            drawRect(
                                color   = color,
                                topLeft = Offset(x * size.width - sz / 2f, y * size.height - sz * 0.3f),
                                size    = Size(sz, sz * 0.55f),
                            )
                        }
                    }
                }

                // Result card (title + buttons, floats centred over everything)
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
                            text       = result ?: "",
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
                                onClick   = { startGame() },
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
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Local helpers

/** Tappable card showing a big X or O glyph, used in the mark-choice popup. */
@Composable
private fun MarkChoiceCard(
    isX: Boolean,
    ring: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(96.dp)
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
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val c     = Offset(size.width / 2f, size.height / 2f)
            val half  = size.width * 0.34f
            val width = size.width * 0.15f
            if (isX) {
                drawLine(KoalaDark, Offset(c.x - half, c.y - half), Offset(c.x + half, c.y + half), strokeWidth = width, cap = StrokeCap.Round)
                drawLine(KoalaDark, Offset(c.x - half, c.y + half), Offset(c.x + half, c.y - half), strokeWidth = width, cap = StrokeCap.Round)
            } else {
                drawCircle(color = ring, radius = half, center = c, style = Stroke(width = width))
            }
        }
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

// Confetti palette — same as RPS
private val confettiColors = listOf(
    Color(0xFFFFD700), Color(0xFFFF6B6B), Color(0xFF90EE90),
    Color(0xFF89CFF0), Color(0xFFFFB347), Color(0xFFE0B4F8),
)
