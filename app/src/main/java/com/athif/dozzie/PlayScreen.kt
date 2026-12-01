package com.athif.dozzie

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────

private data class GameItem(val title: String, @DrawableRes val art: Int, val bg: Color, val route: String)

private val GAMES = listOf(
    GameItem("Rock Paper\nScissors", R.drawable.game_rock_paper_scissors, Color(0xFFFFE3DC), Routes.ROCK_PAPER_SCISSORS),
    GameItem("Tic-tac-toe",         R.drawable.game_tic_tac_toe,          Color(0xFFE4ECF5), Routes.TIC_TAC_TOE),
    GameItem("Memory match",        R.drawable.game_memory_match,          Color(0xFFE6F4EA), Routes.MEMORY_MATCH),
    GameItem("Whack-a-mole",        R.drawable.game_whack_a_mole,          Color(0xFFDFF3E0), Routes.WHACK_A_MOLE),
)

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun PlayScreen(navController: NavController) {
    val context      = LocalContext.current
    val compact      = LocalConfiguration.current.screenHeightDp < 680
    val petId        by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val moodLevel    by AppPreferences.moodLevel(context).collectAsState(initial = 0.72f)
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    val pagerState   = rememberPagerState(pageCount = { 2 })
    var screenActive by remember { mutableStateOf(true) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> screenActive = true
                Lifecycle.Event.ON_PAUSE  -> screenActive = false
                else                      -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Auto-advance carousel every 6 s; skip while backgrounded or user is dragging
    LaunchedEffect(pagerState, screenActive, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        while (true) {
            delay(6_000)
            if (!screenActive || pagerState.isScrollInProgress) continue
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % pagerState.pageCount)
        }
    }

    // Foxie's game pick — chosen once, stable for this screen's lifetime.
    // Low mood nudges the pick toward the calmer Memory match.
    val pickedGame = remember(moodLevel < 0.3f) {
        if (moodLevel < 0.3f) GAMES[2] else GAMES.random()
    }

    Box(Modifier.fillMaxSize().background(KoalaCream)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            // ── Header ────────────────────────────────────────────────────────
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick  = { navController.popBackStack() },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KoalaDark)
                }
                Text(
                    text       = "Play with ${petName(petId)}",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 22.sp,
                    color      = KoalaDark,
                    modifier   = Modifier.padding(start = 4.dp),
                )
            }

            // Carousel sits near the top of the empty zone
            Spacer(Modifier.height(if (compact) 8.dp else 24.dp))

            // ── Carousel ──────────────────────────────────────────────────────
            HorizontalPager(
                state          = pagerState,
                contentPadding = PaddingValues(start = 24.dp, end = 64.dp),
                pageSpacing    = 12.dp,
                modifier       = Modifier.height(if (compact) 160.dp else 190.dp),
            ) { page ->
                when (page) {
                    0 -> MoodCard(moodLevel = moodLevel, compact = compact)
                    1 -> PetPickCard(
                        pickedGame   = pickedGame,
                        petId        = petId,
                        compact      = compact,
                        reduceMotion = reduceMotion,
                        onTap        = { navController.navigate(pickedGame.route) },
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 16.dp else 32.dp))

            // ── Dot indicator ─────────────────────────────────────────────────
            CarouselDots(count = pagerState.pageCount, current = pagerState.currentPage)

            Spacer(Modifier.height(if (compact) 4.dp else 44.dp))

            // ── Game grid (fills remaining height) ────────────────────────────
            LazyVerticalGrid(
                columns               = GridCells.Fixed(2),
                modifier              = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                contentPadding        = PaddingValues(bottom = 24.dp),
                verticalArrangement   = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(GAMES) { game ->
                    PlayCard(game) {
                        navController.navigate(game.route)
                    }
                }
            }
        }

        // ── Bottom nav bar ────────────────────────────────────────────────────
        FloatingNavBar(
            selectedTab = 0,
            onHome      = { navController.popBackStack(Routes.HOME, false) },
            onSettings  = { navController.navigate(Routes.SETTINGS) },
            modifier    = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun MoodCard(moodLevel: Float, compact: Boolean) {
    val trackColor = Color(0xFFE8E0D8)
    val fillColor  = lerp(Color(0xFF8FCBF5), Color(0xFFFFB05A), moodLevel)
    val caption    = when {
        moodLevel < 0.3f -> "Feeling a bit bored…"
        moodLevel < 0.7f -> "Doing okay!"
        else             -> "Ready to play!"
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier            = Modifier.padding(horizontal = 16.dp),
        ) {
            MoodRingGauge(
                moodLevel  = moodLevel,
                size       = if (compact) 88.dp else 108.dp,
                fillColor  = fillColor,
                trackColor = trackColor,
            )
            Text(
                text       = caption,
                fontFamily = Nunito,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 13.sp,
                color      = KoalaDark,
                textAlign  = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MoodRingGauge(moodLevel: Float, size: Dp, fillColor: Color, trackColor: Color) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = this.size.width * 0.095f
            val inset       = strokeWidth / 2f
            val arcTopLeft  = Offset(inset, inset)
            val arcSize     = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)

            // Track ring
            drawArc(
                color      = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter  = false,
                topLeft    = arcTopLeft,
                size       = arcSize,
                style      = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Fill arc
            if (moodLevel > 0.0f) {
                drawArc(
                    color      = fillColor,
                    startAngle = 135f,
                    sweepAngle = 270f * moodLevel,
                    useCenter  = false,
                    topLeft    = arcTopLeft,
                    size       = arcSize,
                    style      = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        // Paw icon in center, tinted to match fill
        Icon(
            imageVector        = Icons.Filled.Pets,
            contentDescription = null,
            tint               = fillColor,
            modifier           = Modifier.size(size * 0.3f),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PetPickCard(
    pickedGame: GameItem,
    petId: String,
    compact: Boolean,
    reduceMotion: Boolean,
    onTap: () -> Unit,
) {
    // Wiggle — always call both hooks, conditionally apply the value
    val transition = rememberInfiniteTransition(label = "wiggle")
    val wiggleAnim by transition.animateFloat(
        initialValue  = -3f,
        targetValue   = 3f,
        animationSpec = infiniteRepeatable(
            animation  = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wiggle",
    )
    val wiggle = if (reduceMotion) 0f else wiggleAnim

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            .background(pickedGame.bg.copy(alpha = 0.72f)),
    ) {
        Row(
            modifier          = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter            = painterResource(pickedGame.art),
                contentDescription = null,
                modifier           = Modifier
                    .size(if (compact) 72.dp else 90.dp)
                    .rotate(wiggle),
                contentScale       = ContentScale.Fit,
            )
            Spacer(Modifier.width(16.dp))
            Column(
                modifier            = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text       = "${petName(petId)}'s pick",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 11.sp,
                    color      = KoalaDark.copy(alpha = 0.55f),
                    textAlign  = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text       = pickedGame.title.replace("\n", " "),
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = if (compact) 17.sp else 19.sp,
                    color      = KoalaDark,
                    lineHeight = 22.sp,
                    textAlign  = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                // "Play now" pill — the only tap target that launches the game
                Box(
                    modifier = Modifier
                        .shadow(3.dp, RoundedCornerShape(50), ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
                        .clip(RoundedCornerShape(50))
                        .background(KoalaDark)
                        .clickable(
                            indication        = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { onTap() }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text       = "Play now",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 12.sp,
                        color      = Color.White,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CarouselDots(count: Int, current: Int) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            if (i > 0) Spacer(Modifier.width(6.dp))
            val selected = i == current
            val dotWidth by animateFloatAsState(
                targetValue   = if (selected) 20f else 6f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                label         = "dot$i",
            )
            Box(
                modifier = Modifier
                    .size(dotWidth.dp, 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) KoalaDark else KoalaDark.copy(alpha = 0.22f)),
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PlayCard(game: GameItem, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed           by interactionSource.collectIsPressedAsState()
    val scale             by animateFloatAsState(
        targetValue   = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "cardScale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .scale(scale)
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x16000000), spotColor = Color(0x16000000))
            .clip(RoundedCornerShape(24.dp))
            .background(game.bg)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
    ) {
        // Art — upper ~65 % of the card; bottom padding gives strip space
        Image(
            painter            = painterResource(game.art),
            contentDescription = null,
            modifier           = Modifier
                .fillMaxSize()
                .padding(top = 20.dp, start = 16.dp, end = 16.dp, bottom = 56.dp),
            contentScale       = ContentScale.Fit,
        )
        // Frosted glass label strip — gradient fades from transparent into white
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f    to Color.White.copy(alpha = 0f),
                        0.32f to Color.White.copy(alpha = 0.82f),
                        1f    to Color.White.copy(alpha = 0.97f),
                    )
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text(
                text       = game.title,
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 15.sp,
                color      = KoalaDark,
                textAlign  = TextAlign.Center,
                lineHeight = 20.sp,
                modifier   = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            )
        }
    }
}
