package com.athif.dozzie

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.filled.Pets
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.BorderColor
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.KoalaPeach
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import com.athif.dozzie.ui.theme.SoftGrey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.atan2
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────

private val IDLE_LINES = listOf(
    "Tap me!",
    "Just chilling...",
    "I'm right here.",
    "Floating around today.",
    "What are you up to?",
    "Miss me?",
)

private val FEED_LINES = listOf(
    "So yummy!",
    "Nom nom nom!",
    "More, please!",
    "That was delicious!",
    "My favourite!",
)

private val TAP_REACTIONS = listOf(
    "Hey! That tickles!",
    "Hehe!",
    "I see you!",
    "You again!",
    "Hi hi hi!",
)

internal fun petName(id: String) = when (id) {
    "koala"    -> "Koko"
    "otter"    -> "Ottie"
    "capybara" -> "Capy"
    "fox"      -> "Foxie"
    else       -> "Koko"
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11  -> "Good morning"
    in 12..17 -> "Good afternoon"
    in 18..21 -> "Good evening"
    else      -> "Hey, night owl"
}

private fun moodAuraColor(level: Float) = when {
    level >= 0.60f -> Color(0xFFFFF0E8)   // warm peach — happy
    level >= 0.30f -> Color(0xFFF5F3EF)   // neutral cream
    else           -> Color(0xFFEDF0F5)   // cool grey-blue — sad
}

// Night palette — the bedtime home-screen scene
private val NightSkyTop     = Color(0xFF202A54)   // indigo sky
private val NightSkyBottom  = Color(0xFF0C1130)   // deep navy
private val NightCloud      = Color(0xFF2C3766)   // cloud silhouettes
private val NightMoon       = Color(0xFFF3EDDA)   // pale moon
private val NightHeading    = Color(0xFFF2EDE0)   // warm cream text
private val NightMuted      = Color(0xFF93A3C7)   // muted blue-grey text
private val NightCardBorder = Color(0x26FFFFFF)   // hairline on translucent cards

// Low-mood warning on the paw meter — muted coral, kin to the Settings danger tone
private val PawWarnCoral = Color(0xFFE06A55)

// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun HomeScreen(navController: NavController) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    // Android 13+ notification permission — the floating service posts a notification
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val petId            by AppPreferences.selectedPet(context).collectAsState(initial = "")
    // Sleep window is user-editable; these drive bedtime, the night scene and sleep restore
    val bedtimeStart     by AppPreferences.bedtimeStart(context).collectAsState(initial = Bedtime.DEFAULT_START_MIN)
    val bedtimeEnd       by AppPreferences.bedtimeEnd(context).collectAsState(initial = Bedtime.DEFAULT_END_MIN)
    val bubbleEnabledFlow by AppPreferences.bubbleEnabled(context).collectAsState(initial = false)
    var bubbleEnabled    by remember { mutableStateOf(false) }
    LaunchedEffect(bubbleEnabledFlow) { bubbleEnabled = bubbleEnabledFlow }

    val density        = LocalDensity.current
    val config         = LocalConfiguration.current
    val screenWidthPx  = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var moodLevel      by remember { mutableFloatStateOf(0.72f) }
    var speechText     by remember { mutableStateOf(IDLE_LINES.random()) }
    var speechKey      by remember { mutableIntStateOf(0) }
    var feedDrawerOpen by remember { mutableStateOf(false) }
    var feedBtnPos     by remember { mutableStateOf(Offset.Zero) }
    var feedBtnSize    by remember { mutableStateOf(IntSize.Zero) }
    var feedingState       by remember { mutableStateOf<FeedingState>(FeedingState.Idle) }
    var draggedFoodIndex   by remember { mutableStateOf<Int?>(null) }
    var eatenSlots         by remember { mutableStateOf(emptySet<Int>()) }
    val emptySlots         = setOfNotNull(draggedFoodIndex) + eatenSlots
    val popScale           = remember { Animatable(1f) }
    // Raw finger position in screen coords; food drawn 56 dp above this
    val dragX              = remember { mutableFloatStateOf(0f) }
    val dragY              = remember { mutableFloatStateOf(0f) }
    // Tilt in degrees, smoothed from horizontal delta; read in graphicsLayer
    val tiltDeg            = remember { mutableFloatStateOf(0f) }
    // Screen-centre of each food tile, updated by onGloballyPositioned
    val foodTilePositions  = remember { Array(3) { Offset.Zero } }
    // Spring-back state: positions animate from finger → tile centre
    val springX      = remember { Animatable(0f) }
    val springY      = remember { Animatable(0f) }
    var isSpringBack by remember { mutableStateOf(false) }
    var eatTrigger    by remember { mutableIntStateOf(0) }
    var happyTrigger  by remember { mutableIntStateOf(0) }
    var sadTrigger    by remember { mutableIntStateOf(0) }
    var restTrigger     by remember { mutableIntStateOf(0) }
    var isResting       by remember { mutableStateOf(false) }
    var restEndMs       by remember { mutableStateOf(0L) }
    var showRestSheet   by remember { mutableStateOf(false) }
    var startAsleepFlag by remember { mutableStateOf(false) }
    var showWakeConfirm  by remember { mutableStateOf(false) }
    var showPlayHint     by remember { mutableStateOf(false) }
    var remainingMs     by remember { mutableStateOf(0L) }
    var restStartMs     by remember { mutableStateOf(0L) }
    var restStartMood   by remember { mutableFloatStateOf(0f) }
    var restTargetMood  by remember { mutableFloatStateOf(0f) }
    // Bedtime is the user's saved sleep window (default 12:00 AM – 6:00 AM)
    fun sleepHour() = Bedtime.isNow(bedtimeStart, bedtimeEnd)
    var isPetSleeping  by remember { mutableStateOf(Bedtime.isNow(bedtimeStart, bedtimeEnd)) }
    // True while the active rest session is the nightly bedtime (not a manual nap)
    var bedtimeRest    by remember { mutableStateOf(false) }
    // Follow edits made in Settings right away, without waiting for the 60 s poll
    LaunchedEffect(bedtimeStart, bedtimeEnd) { isPetSleeping = sleepHour() }
    var showSleepHint  by remember { mutableStateOf(false) }
    // True when the user has disabled system animations (Accessibility → Remove animations)
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    fun dur(ms: Int) = if (reduceMotion) maxOf(ms / 3, 50) else ms
    // Compact layout for small screens (< 680 dp tall) — keeps everything on-screen
    val compact          = config.screenHeightDp < 680
    val petSizeDp        = if (compact) 190.dp else 270.dp
    val auraSizeDp       = if (compact) 180.dp else 260.dp
    val topRowExtraDp    = if (compact) 8.dp   else 24.dp
    val speechPetGapDp   = if (compact) 4.dp   else 10.dp
    val namePawsGapDp    = if (compact) 6.dp   else 18.dp
    val navSpacerDp      = if (compact) 72.dp  else 100.dp
    val view         = LocalView.current
    // Pre-computed pixel offset: food drawn this far above the finger
    val offsetUpPx   = with(density) { 56.dp.toPx() }
    // Pet canvas bounding box in screen coords, updated once on first layout
    var petBoxOrigin by remember { mutableStateOf(Offset.Zero) }
    var petBoxSizePx by remember { mutableFloatStateOf(0f) }
    // Mouth zone in screen coords — derived from pet box + per-pet SVG data
    val mouth     = mouthDataForPet(petId)
    val svgScale  = if (petBoxSizePx > 0f) petBoxSizePx / 512f else 0f
    val mouthCx   = petBoxOrigin.x + mouth.svgCx   * svgScale
    val mouthCy   = petBoxOrigin.y + mouth.svgCy   * svgScale
    val mouthR    = mouth.svgOpenHalfWidth * 1.4f   * svgScale

    fun setSpeech(text: String) { speechText = text; speechKey++ }

    LaunchedEffect(Unit) {
        while (true) { delay(8_000); if (!isResting && moodLevel > 0.4f) setSpeech(IDLE_LINES.random()) }
    }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); if (!isResting) moodLevel = max(0f, moodLevel - 0.005f) }
    }
    // Persist moodLevel after it settles (debounced)
    LaunchedEffect(moodLevel) {
        delay(2_000)
        AppPreferences.setMoodLevel(context, moodLevel)
    }
    // Update paw fill every 10 s while resting
    LaunchedEffect(isResting, restStartMs, restEndMs) {
        if (!isResting || restStartMs == 0L || restEndMs == 0L) return@LaunchedEffect
        while (true) {
            val duration = (restEndMs - restStartMs).toFloat()
            val progress = if (duration > 0f)
                ((System.currentTimeMillis() - restStartMs).toFloat() / duration).coerceIn(0f, 1f)
            else 1f
            moodLevel = restStartMood + (restTargetMood - restStartMood) * progress
            delay(10_000)
        }
    }
    // Re-arms on a window edit so the nightly tick can't keep reading stale times
    LaunchedEffect(bedtimeStart, bedtimeEnd) {
        while (true) { delay(60_000); isPetSleeping = sleepHour() }
    }
    LaunchedEffect(showSleepHint) {
        if (!showSleepHint) return@LaunchedEffect
        delay(1_500)
        showSleepHint = false
    }
    fun sendRestStart(endMs: Long) {
        if (!bubbleEnabled || !Settings.canDrawOverlays(context)) return
        context.startService(Intent(context, FloatingKoalaService::class.java).also {
            it.action = FloatingKoalaService.ACTION_REST_START
            it.putExtra(FloatingKoalaService.EXTRA_REST_UNTIL, endMs)
        })
    }
    fun sendRestEnd() {
        if (!bubbleEnabled || !Settings.canDrawOverlays(context)) return
        context.startService(Intent(context, FloatingKoalaService::class.java).also {
            it.action = FloatingKoalaService.ACTION_REST_END
        })
    }
    // ── Bedtime auto-rest ─────────────────────────────────────────────────────
    // During bedtime the pet starts an automatic rest session until the saved
    // wake-up time by reusing the manual-rest machinery: the canvas sleeps,
    // feed/play/tap are blocked, the floating bubble sleeps, and mood refills
    // overnight (0.125/h). Waking is unavailable during bedtime (see onRest /
    // onTapPet below).
    LaunchedEffect(isResting, isPetSleeping) {
        // Check the real clock, not the 60 s-polled flag — avoids a race where the
        // wake-up time passes before the poll clears isPetSleeping
        if (!sleepHour() || isResting) return@LaunchedEffect
        // Small settle delay so the on-open mood restore completes first
        delay(800)
        if (!sleepHour() || isResting) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val endMs = Bedtime.nextEndMs(bedtimeStart, bedtimeEnd, now)
        if (endMs <= now) return@LaunchedEffect
        // Close any open feeding UI
        feedDrawerOpen   = false
        draggedFoodIndex = null
        if (feedingState !is FeedingState.Idle) feedingState = FeedingState.Idle
        // Anchor the session at the window's start, not "now": opening the app
        // mid-night (e.g. after days away) must credit the sleep already elapsed,
        // so the paws read as if the pet charged while the app was closed.
        val windowStartMs = Bedtime.currentWindowStartMs(bedtimeStart, bedtimeEnd, now)
        // Bedtime sleep always recharges to full by the wake-up time; the charge
        // spreads linearly across the whole window.
        val startMood  = moodLevel
        restStartMs    = windowStartMs
        restStartMood  = startMood
        restTargetMood = 1f
        scope.launch {
            AppPreferences.startRestSession(
                context     = context,
                endMs       = endMs,
                startMs     = windowStartMs,
                startMood   = startMood,
                targetMood  = 1f,
                bedtime     = true,
            )
        }
        restEndMs   = endMs
        restTrigger++
        isResting   = true
        bedtimeRest = true
        setSpeech("Zzz…")
        sendRestStart(endMs)
    }
    // Clears the saved rest session in the background (app-scoped, survives screen close)
    fun clearRestDs() { AppPreferences.clearRestSessionInBackground(context) }
    fun computeRestMood(): Float {
        val duration = (restEndMs - restStartMs).toFloat()
        if (restStartMs == 0L || duration <= 0f) return moodLevel
        val progress = ((System.currentTimeMillis() - restStartMs).toFloat() / duration).coerceIn(0f, 1f)
        return restStartMood + (restTargetMood - restStartMood) * progress
    }
    fun handleWakeUp() {
        val before     = moodLevel
        val wasBedtime = bedtimeRest
        val finalMood  = if (restStartMs != 0L) computeRestMood() else moodLevel
        moodLevel = finalMood
        // Mood and the rest session are persisted together, and the rest clear runs on
        // an app-scoped coroutine so closing the app right after waking can't lose it
        scope.launch { AppPreferences.setMoodLevel(context, finalMood) }
        isResting = false; restEndMs = 0L; restStartMs = 0L; restStartMood = 0f; restTargetMood = 0f
        startAsleepFlag = false; bedtimeRest = false; clearRestDs(); sendRestEnd()
        // Drop the night scene immediately instead of waiting for the 60 s poll —
        // otherwise the screen stays in bedtime mode for up to a minute after waking.
        if (wasBedtime) isPetSleeping = false
        if (finalMood > before + 0.001f) setSpeech("Ahh, feeling refreshed.")
    }
    // A sleep-window edit applies to the night in progress: the pet wakes if the new
    // window no longer covers now, otherwise its wake-up time and mood fill are
    // recalculated. Manual naps keep their own end time.
    LaunchedEffect(bedtimeStart, bedtimeEnd) {
        if (!isResting || !bedtimeRest) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (!sleepHour()) { handleWakeUp(); return@LaunchedEffect }
        val newEnd = Bedtime.nextEndMs(bedtimeStart, bedtimeEnd, now)
        if (newEnd <= now || newEnd == restEndMs) return@LaunchedEffect
        // Re-anchor the session at the edited window's start so the charge
        // timeline tracks the new window; the wake-up target stays full.
        // Starting from the pet's current mood keeps the charge continuous at
        // the edit moment — no dip or jump, it just re-aims at the new wake.
        val newStartMs = Bedtime.currentWindowStartMs(bedtimeStart, bedtimeEnd, now)
        restStartMs    = newStartMs
        restStartMood  = moodLevel
        restTargetMood = 1f
        restEndMs      = newEnd
        scope.launch {
            AppPreferences.startRestSession(
                context     = context,
                endMs       = newEnd,
                startMs     = newStartMs,
                startMood   = moodLevel,
                targetMood  = 1f,
                bedtime     = true,
            )
        }
        sendRestStart(newEnd)
    }
    LaunchedEffect(isResting, restEndMs) {
        if (!isResting || restEndMs == 0L) { remainingMs = 0L; return@LaunchedEffect }
        while (true) {
            remainingMs = (restEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remainingMs == 0L) break
            delay(1_000)
        }
    }
    // Restore mood + rest state after app reopen; apply offline decay for time spent closed
    LaunchedEffect(Unit) {
        // One-time repair: older builds could leave a rest session behind (the removed
        // preview-night toggle started a real 2-hour rest). Wipe it once so a stale
        // session can never make the pet look asleep on every launch.
        if (!AppPreferences.restCleanupDone(context).first()) {
            AppPreferences.clearRestSession(context)
            AppPreferences.setRestCleanupDone(context)
        }

        val savedMood    = AppPreferences.moodLevel(context).first()
        val lastSavedMs  = AppPreferences.moodLastSavedMs(context).first()
        val savedEndMs   = AppPreferences.restUntil(context).first()
        val savedStartMs = AppPreferences.restStartMs(context).first()
        val now          = System.currentTimeMillis()

        // A stored rest is only trusted if it started in the past, ends in the future,
        // and isn't longer than the longest rest the UI can create — a bedtime window
        // can be up to ~24 h, so the ceiling has to clear that
        val restIsValid = savedEndMs > now &&
            savedStartMs > 0L && savedStartMs <= now &&
            (savedEndMs - savedStartMs) <= 26 * 3_600_000L

        when {
            restIsValid -> {
                // Still resting — no decay during rest. Compute the paw fill from
                // the stored timestamps so a reopen mid-session shows the charge
                // the pet accumulated while the app was closed, not the stale
                // last-saved mood, then persist it.
                val sMood = AppPreferences.restStartMood(context).first()
                val tMood = AppPreferences.restTargetMood(context).first()
                // One-time migration: bedtime sessions written by older builds
                // charged only +0.125/h from the moment the app was opened, so a
                // mid-window open never caught up. Drop those so the auto-rest
                // effect recreates them anchored at the window start (full by wake).
                if (AppPreferences.restIsBedtime(context).first() && tMood < 0.999f) {
                    AppPreferences.clearRestSession(context)
                    return@LaunchedEffect
                }
                val durationMs = (savedEndMs - savedStartMs).toFloat()
                val progress   = if (durationMs > 0f)
                    ((now - savedStartMs).toFloat() / durationMs).coerceIn(0f, 1f)
                else 1f
                val restoredMood = (sMood + (tMood - sMood) * progress).coerceIn(0f, 1f)
                moodLevel      = restoredMood
                restStartMs    = savedStartMs
                restStartMood  = sMood
                restTargetMood = tMood
                restEndMs       = savedEndMs
                isResting       = true
                bedtimeRest     = AppPreferences.restIsBedtime(context).first()
                startAsleepFlag = true
                restTrigger     = 1
                setSpeech("Zzz…")
                scope.launch { AppPreferences.setMoodLevel(context, restoredMood) }
            }
            savedEndMs != 0L && savedEndMs <= now -> {
                // Rest ended while app was away — start from target, then decay from rest end → now
                val savedTarget   = AppPreferences.restTargetMood(context).first()
                val base          = (if (savedTarget > 0f) savedTarget else savedMood).coerceIn(0f, 1f)
                val elapsedMins   = ((now - savedEndMs).coerceAtLeast(0L)) / 60_000f
                val finalMood     = (base - 0.005f * elapsedMins).coerceIn(0f, 1f)
                moodLevel = finalMood
                scope.launch { AppPreferences.setMoodLevel(context, finalMood) }
                clearRestDs()
                sendRestEnd()
            }
            else -> {
                // No rest, or a leftover/unusable record — drop it, then apply normal decay
                if (savedEndMs != 0L) clearRestDs()
                val elapsedMins = if (lastSavedMs in 1..now) (now - lastSavedMs) / 60_000f else 0f
                moodLevel = (savedMood - 0.005f * elapsedMins).coerceIn(0f, 1f)
                scope.launch { AppPreferences.setMoodLevel(context, moodLevel) }
                sendRestEnd()
            }
        }
    }
    LaunchedEffect(restEndMs) {
        if (restEndMs == 0L) return@LaunchedEffect
        // Sleep exactly until the end instead of polling every 5 s — the wake
        // animation starts within milliseconds of the countdown hitting zero.
        val wait = restEndMs - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        restTrigger = 0   // triggers canvas wake animation → onWakeUp → handleWakeUp()
    }
    // Safety net: if canvas callbacks never fired (animation interrupted), unblock after timeout
    LaunchedEffect(eatTrigger) {
        if (eatTrigger == 0) return@LaunchedEffect
        delay(dur(4000).toLong())
        if (feedingState is FeedingState.Eating) {
            eatenSlots    = emptySet()
            feedingState  = FeedingState.Idle
        }
    }

    // Cancel any in-progress drag when the app backgrounds or screen rotates
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && draggedFoodIndex != null) {
                isSpringBack       = false
                draggedFoodIndex   = null
                feedingState       = FeedingState.Idle
                tiltDeg.floatValue = 0f
                scope.launch { popScale.snapTo(1f) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Reset all drag state if HomeScreen leaves composition (e.g. nav pop)
    DisposableEffect(Unit) {
        onDispose {
            draggedFoodIndex   = null
            isSpringBack       = false
            tiltDeg.floatValue = 0f
            if (feedingState !is FeedingState.Idle) feedingState = FeedingState.Idle
        }
    }

    // Shared flight animation: food flies from (fromX, fromY) in screen coords to the mouth.
    // Called by both the drop-on-mouth path and the tap-to-feed path.
    fun startFeedFlight(idx: Int, fromX: Float, fromY: Float) {
        // Block further interactions immediately — before the coroutine starts
        feedingState         = FeedingState.Eating
        draggedFoodIndex     = idx
        dragX.floatValue     = fromX
        dragY.floatValue     = fromY + offsetUpPx
        tiltDeg.floatValue   = 0f
        isSpringBack         = true
        scope.launch {
            springX.snapTo(fromX)
            springY.snapTo(fromY + offsetUpPx)
            val js = launch { popScale.animateTo(0f, tween(dur(200))) }
            val jx = launch { springX.animateTo(mouthCx, tween(dur(220), easing = FastOutSlowInEasing)) }
            springY.animateTo(mouthCy + offsetUpPx, tween(dur(220), easing = FastOutSlowInEasing))
            jx.join(); js.join()
            isSpringBack     = false
            eatenSlots       = setOf(idx)
            draggedFoodIndex = null
            popScale.snapTo(1f)
            eatTrigger++
        }
    }

    fun setBubble(on: Boolean) {
        scope.launch {
            AppPreferences.setBubbleEnabled(context, on)
            bubbleEnabled = on
            if (on) {
                if (!Settings.canDrawOverlays(context)) {
                    navController.navigate(Routes.OVERLAY_PERMISSION); return@launch
                }
                // Android 13+ — ask for the notification permission the service needs
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                context.startForegroundService(
                    Intent(context, FloatingKoalaService::class.java).apply {
                        putExtra(FloatingKoalaService.EXTRA_PET_ID, petId)
                    }
                )
                setSpeech("I'm out there floating!")
            } else {
                context.stopService(Intent(context, FloatingKoalaService::class.java))
                setSpeech("I'll stay here with you.")
            }
        }
    }

    fun doWake() { restTrigger = 0 }   // canvas wake anim → onWakeUp → handleWakeUp()
    fun onFeed()   { if (!isResting) feedDrawerOpen = !feedDrawerOpen }
    fun onPlay()   {
        when {
            isPetSleeping -> showSleepHint = true    // bedtime wording
            isResting     -> scope.launch { showPlayHint = true; delay(1_500); showPlayHint = false }
            else          -> navController.navigate(Routes.PLAY)
        }
    }
    fun onRest()   {
        when {
            isPetSleeping     -> showSleepHint = true    // bedtime — cannot be woken
            isResting         -> showWakeConfirm = true
            moodLevel <= 0.4f -> setSpeech("I'm hungry…")   // block rest while hungry
            else              -> showRestSheet = true
        }
    }
    fun onTapPet() {
        when {
            isPetSleeping   -> showSleepHint = true    // bedtime — cannot be woken
            isResting       -> showWakeConfirm = true
            moodLevel <= 0.4f -> setSpeech("I'm hungry…")
            else            -> setSpeech(TAP_REACTIONS.random())
        }
    }

    // Status bar icons: dark over the cream day screen, light over the night sky
    DisposableEffect(isPetSleeping) {
        val window = (context as? Activity)?.window
        window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !isPetSleeping }
        onDispose {
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = true }
        }
    }

    // Animated aura color behind the pet
    val auraColor by animateColorAsState(
        targetValue   = moodAuraColor(moodLevel),
        animationSpec = if (reduceMotion) snap() else tween(1200),
        label         = "aura",
    )
    // Paw-meter border: amber while charging, coral when the pet is awake and
    // down to 2 paws or fewer (feed or rest needed), transparent otherwise.
    // Resting and bedtime always win over the warning.
    val needsAttention = !isResting && !isPetSleeping && moodLevel <= 0.4f
    // Lock speech to "I'm hungry…" while energy is at 2 paws or below.
    // After feeding, allow the reaction text to show briefly (happyTrigger
    // as key restarts the effect), then snap back if still hungry.
    LaunchedEffect(needsAttention, happyTrigger) {
        if (!needsAttention) return@LaunchedEffect
        if (happyTrigger > 0) delay(2800)
        setSpeech("I'm hungry…")
    }
    val chargeBorderColor by animateColorAsState(
        targetValue   = when {
            isResting      -> Color(0xFFFFCC00).copy(alpha = 0.65f)
            needsAttention -> PawWarnCoral.copy(alpha = 0.78f)
            else           -> Color.Transparent
        },
        animationSpec = tween(700),
        label         = "chargeBorder",
    )
    // Gentle urgency pulse on the warning border only; flat under reduce-motion
    val warnPulse by rememberInfiniteTransition(label = "warnPulse").animateFloat(
        initialValue  = if (reduceMotion) 0.78f else 0.55f,
        targetValue   = if (reduceMotion) 0.78f else 0.9f,
        animationSpec = infiniteRepeatable(
            tween(if (reduceMotion) 100_000 else 1600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label         = "warnPulseAlpha",
    )
    val pawBorderColor = if (needsAttention) PawWarnCoral.copy(alpha = warnPulse) else chargeBorderColor

    // ─────────────────────────────────────────────────────────────────────────

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream),
    ) {
        // ── Night sky — fades in over everything while the pet sleeps ────────
        NightSky(visible = isPetSleeping, reduceMotion = reduceMotion)

        Column(
            modifier            = Modifier
                .fillMaxSize()
                .padding(top = 48.dp),         // status bar space
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // ── Top bar ───────────────────────────────────────────────────────
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(top = topRowExtraDp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                // Title crossfades to the bedtime message at night
                AnimatedContent(
                    targetState    = isPetSleeping,
                    transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(500)) },
                    label          = "night_title",
                ) { night ->
                    Column {
                        Text(
                            text       = if (night) "Good Night" else greeting(),
                            fontFamily = Nunito,
                            fontSize   = 13.sp,
                            color      = if (night) NightMuted else MutedText,
                        )
                        Text(
                            text       = if (night) "${petName(petId)} is sleeping" else "How's ${petName(petId)}?",
                            fontFamily = Fredoka,
                            fontWeight = FontWeight.SemiBold,
                            fontSize   = 22.sp,
                            color      = if (night) NightHeading else KoalaDark,
                        )
                    }
                }

                // Compact bubble toggle — icon only (hidden during bedtime)
                AnimatedVisibility(
                    visible = !isPetSleeping,
                    enter   = fadeIn(tween(400)),
                    exit    = fadeOut(tween(300)),
                ) {
                    BubbleIconToggle(enabled = bubbleEnabled, reduceMotion = reduceMotion, onToggle = { setBubble(it) })
                }
            }

            Spacer(Modifier.weight(0.3f))

            // ── Speech bubble / countdown / hidden at night ───────────────────
            AnimatedContent(
                targetState    = when {
                    isPetSleeping -> "night"
                    isResting     -> "rest"
                    else          -> "speech"
                },
                transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(260)) },
                label          = "sleep_speech",
            ) { state ->
                when (state) {
                    "rest"   -> CountdownBubble(remainingMs)
                    "speech" -> SpeechBubble(text = speechText, key = speechKey)
                    else     -> Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(speechPetGapDp))

            // ── Pet + aura ────────────────────────────────────────────────────
            Box(
                modifier         = Modifier.size(petSizeDp),
                contentAlignment = Alignment.Center,
            ) {
                // Soft radial aura behind the pet — hidden over the night sky
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isPetSleeping,
                    enter   = androidx.compose.animation.fadeIn(tween(500)),
                    exit    = androidx.compose.animation.fadeOut(tween(500)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(auraSizeDp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(auraColor, KoalaCream),
                                ),
                            ),
                    )
                }
                // Pet canvas
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            petBoxOrigin = coords.positionInRoot()
                            petBoxSizePx = coords.size.width.toFloat()
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { onTapPet() },
                    contentAlignment = Alignment.Center,
                ) {
                    val isAnticipating = draggedFoodIndex != null
                    val anticipateX    = if (isAnticipating) dragX.floatValue - (petBoxOrigin.x + petBoxSizePx / 2f) else 0f
                    val overMouth      = (feedingState as? FeedingState.Dragging)?.overMouth ?: false
                    when (petId) {
                        "otter"    -> OtterCanvas(modifier    = Modifier.fillMaxSize(), anticipate = isAnticipating, anticipateX = anticipateX, overMouth = overMouth, eatTrigger = eatTrigger, onMunchDone = { happyTrigger++ }, happyTrigger = happyTrigger, onHappyDone = { moodLevel = (moodLevel + 0.15f).coerceAtMost(1f); eatenSlots = emptySet(); setSpeech(FEED_LINES.random()); feedingState = FeedingState.Idle }, sadTrigger = sadTrigger, onSadDone = { feedingState = FeedingState.Idle }, restTrigger = restTrigger, startAsleep = startAsleepFlag, onWakeUp = { handleWakeUp() }, reduceMotion = reduceMotion, persistentSad = needsAttention)
                        "capybara" -> CapybaraCanvas(modifier = Modifier.fillMaxSize(), anticipate = isAnticipating, anticipateX = anticipateX, overMouth = overMouth, eatTrigger = eatTrigger, onMunchDone = { happyTrigger++ }, happyTrigger = happyTrigger, onHappyDone = { moodLevel = (moodLevel + 0.15f).coerceAtMost(1f); eatenSlots = emptySet(); setSpeech(FEED_LINES.random()); feedingState = FeedingState.Idle }, sadTrigger = sadTrigger, onSadDone = { feedingState = FeedingState.Idle }, restTrigger = restTrigger, startAsleep = startAsleepFlag, onWakeUp = { handleWakeUp() }, reduceMotion = reduceMotion, persistentSad = needsAttention)
                        "fox"      -> FoxCanvas(modifier      = Modifier.fillMaxSize(), anticipate = isAnticipating, anticipateX = anticipateX, overMouth = overMouth, eatTrigger = eatTrigger, onMunchDone = { happyTrigger++ }, happyTrigger = happyTrigger, onHappyDone = { moodLevel = (moodLevel + 0.15f).coerceAtMost(1f); eatenSlots = emptySet(); setSpeech(FEED_LINES.random()); feedingState = FeedingState.Idle }, sadTrigger = sadTrigger, onSadDone = { feedingState = FeedingState.Idle }, restTrigger = restTrigger, startAsleep = startAsleepFlag, onWakeUp = { handleWakeUp() }, reduceMotion = reduceMotion, persistentSad = needsAttention)
                        else       -> KoalaCanvas(modifier    = Modifier.fillMaxSize(), anticipate = isAnticipating, anticipateX = anticipateX, overMouth = overMouth, eatTrigger = eatTrigger, onMunchDone = { happyTrigger++ }, happyTrigger = happyTrigger, onHappyDone = { moodLevel = (moodLevel + 0.15f).coerceAtMost(1f); eatenSlots = emptySet(); setSpeech(FEED_LINES.random()); feedingState = FeedingState.Idle }, sadTrigger = sadTrigger, onSadDone = { feedingState = FeedingState.Idle }, restTrigger = restTrigger, startAsleep = startAsleepFlag, onWakeUp = { handleWakeUp() }, reduceMotion = reduceMotion, persistentSad = needsAttention)
                    }

                    // Drifting "z z" puffs while she sleeps — above her right ear
                    if (isResting) {
                        SleepZzz(
                            modifier     = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-38).dp, y = (-12).dp),
                            night        = isPetSleeping,
                            reduceMotion = reduceMotion,
                        )
                    }
                }
            }

            // ── Pet name ──────────────────────────────────────────────────────
            Spacer(Modifier.height(8.dp))
            val nightNameColor by animateColorAsState(
                targetValue   = if (isPetSleeping) NightHeading else KoalaDark,
                animationSpec = tween(700),
                label         = "pet_name_color",
            )
            Text(
                text       = petName(petId),
                fontFamily = Fredoka,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 30.sp,
                color      = nightNameColor,
            )

            // ── Mood paws ─────────────────────────────────────────────────────
            Spacer(Modifier.height(namePawsGapDp))
            Box(contentAlignment = Alignment.Center) {
                // Fixed padding always reserved so layout never shifts when border appears
                Box(
                    modifier         = Modifier
                        .border(1.5.dp, pawBorderColor, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MoodPaws(level = moodLevel, isResting = isResting, night = isPetSleeping, reduceMotion = reduceMotion)
                }
                // Lightning bolt floated independently to the left — doesn't affect paw layout
                androidx.compose.animation.AnimatedVisibility(
                    visible  = isResting,
                    enter    = fadeIn(tween(500)),
                    exit     = fadeOut(tween(400)),
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = (-22).dp),
                ) {
                    LightningIcon(Modifier.size(14.dp))
                }
                // Exclamation mark in the same slot while the pet needs attention
                androidx.compose.animation.AnimatedVisibility(
                    visible  = needsAttention,
                    enter    = fadeIn(tween(500)),
                    exit     = fadeOut(tween(400)),
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = (-22).dp),
                ) {
                    ExclamationIcon(Modifier.size(14.dp))
                }
            }

            Spacer(Modifier.weight(1f))

            // ── Care shelf / big bedtime timer ────────────────────────────────
            AnimatedContent(
                targetState    = isPetSleeping,
                transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(450)) },
                label          = "night_bottom",
            ) { night ->
                if (night) {
                    WakeTimerCard(
                        petName     = petName(petId),
                        remainingMs = remainingMs,
                        modifier    = Modifier.padding(bottom = 64.dp),
                    )
                } else {
                    CareShelf(
                        modifier         = Modifier.offset(y = (-46).dp),
                        onFeedPositioned = { pos, size -> feedBtnPos = pos; feedBtnSize = size },
                        onFeed           = { onFeed() },
                        onPlay           = { onPlay() },
                        onRest           = { onRest() },
                        isResting        = isResting,
                        petName          = petName(petId),
                        reduceMotion     = reduceMotion,
                        onWake           = { doWake() },
                    )
                }
            }

            // Space for floating nav bar
            Spacer(Modifier.height(navSpacerDp))
        }

        // ── Fruit panel — same width as Feed button, opens upward from it ────
        if (feedBtnSize.width > 0) {
            val feedLeftDp  = with(density) { feedBtnPos.x.toDp() }
            val feedTopDp   = with(density) { feedBtnPos.y.toDp() }
            val feedWidthDp = with(density) { feedBtnSize.width.toDp() }

            // Container fills from screen top down to the feed button's top edge.
            // AnimatedVisibility is bottom-aligned inside it, so expandFrom=Bottom
            // correctly grows the panel upward and shrinkTowards=Bottom collapses it
            // back down — matching the visual connection to the Feed card.
            Box(
                modifier         = Modifier
                    .absoluteOffset(x = feedLeftDp, y = 0.dp)
                    .width(feedWidthDp)
                    .height(feedTopDp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(
                    visible = feedDrawerOpen,
                    enter   = expandVertically(
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
                        expandFrom    = Alignment.Bottom,
                    ) + fadeIn(tween(160)),
                    exit    = shrinkVertically(
                        animationSpec = tween(230, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom,
                    ) + fadeOut(tween(180)),
                ) {
                    // Sleep hint pill — floats just above the panel
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSleepHint,
                        enter   = androidx.compose.animation.fadeIn(tween(150)) + androidx.compose.animation.scaleIn(initialScale = 0.9f),
                        exit    = androidx.compose.animation.fadeOut(tween(300)),
                        modifier = Modifier.align(Alignment.TopCenter).padding(bottom = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color(0x18000000), spotColor = Color(0x18000000))
                                .clip(RoundedCornerShape(50))
                                .background(KoalaDark.copy(alpha = 0.88f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text       = "Shh… ${petName(petId)} is sleeping",
                                fontFamily = Nunito,
                                fontWeight = FontWeight.Bold,
                                fontSize   = 13.sp,
                                color      = Color.White,
                                textAlign  = TextAlign.Center,
                            )
                        }
                    }

                    FruitPanel(
                        petId        = petId,
                        petName      = petName(petId),
                        emptySlots   = emptySlots,
                        liftedIndex  = draggedFoodIndex,
                        isSleeping   = isPetSleeping,
                        onSleepTap   = { showSleepHint = true },
                        onTilePositioned = { idx, pos -> foodTilePositions[idx] = pos },
                        onPickUp     = { idx, fx, fy ->
                            if (draggedFoodIndex == null && (feedingState is FeedingState.Idle || feedingState is FeedingState.Missed)) {
                                if (feedingState is FeedingState.Missed) sadTrigger = 0
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                dragX.floatValue = fx
                                dragY.floatValue = fy
                                draggedFoodIndex = idx
                                feedingState = FeedingState.Dragging(idx, overMouth = false)
                                scope.launch {
                                    if (reduceMotion) popScale.snapTo(1f)
                                    else popScale.animateTo(1.3f, spring(dampingRatio = 0.45f, stiffness = 320f))
                                }
                            }
                        },
                        onDrag       = { rawFx, rawFy ->
                            // Clamp to screen bounds (food is drawn offsetUpPx above finger)
                            val halfPx = with(density) { 25.dp.toPx() }
                            val fx = rawFx.coerceIn(halfPx, screenWidthPx - halfPx)
                            val fy = rawFy.coerceIn(offsetUpPx + halfPx, screenHeightPx)
                            // Tilt is decorative — omit under reduce-motion
                            if (!reduceMotion) {
                                val deltaX = fx - dragX.floatValue
                                val target = (deltaX * 0.5f).coerceIn(-12f, 12f)
                                tiltDeg.floatValue = tiltDeg.floatValue * 0.65f + target * 0.35f
                            }
                            dragX.floatValue = fx
                            dragY.floatValue = fy
                            // Zone check: food visual centre is 56dp above the finger
                            val foodCy = fy - offsetUpPx
                            val dx = fx - mouthCx
                            val dy = foodCy - mouthCy
                            val over = mouthR > 0f && dx * dx + dy * dy <= mouthR * mouthR
                            val cur = draggedFoodIndex
                            if (cur != null) {
                                val prevOver = (feedingState as? FeedingState.Dragging)?.overMouth ?: false
                                if (over != prevOver) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                feedingState = FeedingState.Dragging(cur, over)
                            }
                        },
                        onRelease    = { idx ->
                            if (draggedFoodIndex == idx) {
                                tiltDeg.floatValue = 0f
                                val wasOverMouth = (feedingState as? FeedingState.Dragging)?.overMouth ?: false
                                if (wasOverMouth) {
                                    // ── Fly into mouth — reuse shared flight path ──
                                    startFeedFlight(idx, dragX.floatValue, dragY.floatValue - offsetUpPx)
                                } else {
                                    // ── Miss: spring back to tile ──
                                    val tileCenter = foodTilePositions[idx]
                                    isSpringBack = true
                                    scope.launch {
                                        springX.snapTo(dragX.floatValue)
                                        springY.snapTo(dragY.floatValue)
                                        val missSpec: AnimationSpec<Float> = if (reduceMotion) tween(dur(300)) else spring(dampingRatio = 0.6f, stiffness = 300f)
                                    val jx = launch { springX.animateTo(tileCenter.x, missSpec) }
                                        springY.animateTo(tileCenter.y + offsetUpPx, missSpec)
                                        jx.join()
                                        isSpringBack    = false
                                        popScale.snapTo(1f)
                                        draggedFoodIndex = null
                                        feedingState    = FeedingState.Missed
                                        sadTrigger++
                                    }
                                }
                            }
                        },
                        onCancel     = {
                            // System-cancelled drag (e.g. gesture nav swipe) — no sad
                            isSpringBack    = false
                            draggedFoodIndex = null
                            feedingState    = FeedingState.Idle
                            scope.launch { popScale.snapTo(1f) }
                        },
                        onTap        = { idx ->
                            if (feedingState is FeedingState.Idle || feedingState is FeedingState.Missed) {
                                if (feedingState is FeedingState.Missed) sadTrigger = 0
                                val tileCenter = foodTilePositions[idx]
                                startFeedFlight(idx, tileCenter.x, tileCenter.y)
                            }
                        },
                    )
                }
            }
        }

        // ── Lifted food overlay — rendered above panel + nav bar ─────────────
        // graphicsLayer lambda reads dragX/dragY State holders at draw time:
        // changes invalidate only the draw layer, never trigger recomposition.
        draggedFoodIndex?.let { idx ->
            val food = foodsForPet(petId).getOrNull(idx) ?: return@let
            Image(
                painter            = painterResource(food.drawable),
                contentDescription = null,
                modifier           = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        val halfPx   = 22.dp.toPx()
                        val offsetUp = 56.dp.toPx()
                        val cx = if (isSpringBack) springX.value else dragX.floatValue
                        val cy = if (isSpringBack) springY.value else dragY.floatValue
                        translationX       = cx - halfPx
                        translationY       = cy - halfPx - offsetUp
                        scaleX             = popScale.value
                        scaleY             = popScale.value
                        rotationZ          = tiltDeg.floatValue
                        shadowElevation    = 10.dp.toPx()
                        shape              = CircleShape
                        ambientShadowColor = Color(0x33000000)
                        spotShadowColor    = Color(0x55000000)
                    },
            )
        }

        // ── Wake confirm popup ────────────────────────────────────────────────
        if (showWakeConfirm) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { showWakeConfirm = false },
            )
        }
        AnimatedVisibility(
            visible  = showWakeConfirm,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
        ) {
            WakeConfirmCard(
                petName = petName(petId),
                onYes   = { showWakeConfirm = false; doWake() },
                onNo    = { showWakeConfirm = false },
            )
        }

        // ── Rest bottom sheet ─────────────────────────────────────────────────
        if (showRestSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { showRestSheet = false },
            )
        }
        AnimatedVisibility(
            visible  = showRestSheet,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
        ) {
            RestSheet(
                petName   = petName(petId),
                onDismiss = { showRestSheet = false },
                onSelect  = { durationMs ->
                    showRestSheet = false
                    val now        = System.currentTimeMillis()
                    val endMs      = now + durationMs
                    val startMood  = moodLevel
                    val hours      = durationMs / 3_600_000.0
                    val targetMood = min(1f, startMood + (0.125 * hours).toFloat())
                    restStartMs    = now
                    restStartMood  = startMood
                    restTargetMood = targetMood
                    scope.launch {
                        AppPreferences.startRestSession(
                            context     = context,
                            endMs       = endMs,
                            startMs     = now,
                            startMood   = startMood,
                            targetMood  = targetMood,
                            bedtime     = false,
                        )
                    }
                    restEndMs   = endMs
                    restTrigger++
                    isResting   = true
                    bedtimeRest = false
                    setSpeech("Zzz…")
                    sendRestStart(endMs)
                },
            )
        }

        // ── Play-blocked sleep hint ───────────────────────────────────────────
        AnimatedVisibility(
            visible  = showPlayHint,
            enter    = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f),
            exit     = fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 128.dp),
        ) {
            Box(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color(0x18000000), spotColor = Color(0x18000000))
                    .clip(RoundedCornerShape(50))
                    .background(KoalaDark.copy(alpha = 0.88f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text       = "Shh… ${petName(petId)} is resting",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 13.sp,
                    color      = Color.White,
                    textAlign  = TextAlign.Center,
                )
            }
        }

        // ── Floating nav bar ──────────────────────────────────────────────────
        FloatingNavBar(
            night      = isPetSleeping,
            selectedTab = 0,
            onSettings = { navController.navigate(Routes.SETTINGS) },
            modifier   = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        )
    }
}

// ── Speech bubble ─────────────────────────────────────────────────────────────

@Composable
private fun SpeechBubble(text: String, key: Int) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier         = Modifier.padding(horizontal = 48.dp),
    ) {
        AnimatedContent(
            targetState   = key,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label         = "speech",
        ) {
            Box(
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text       = text,
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 15.sp,
                    color      = KoalaDark,
                    textAlign  = TextAlign.Center,
                )
            }
        }
        // Triangle tail pointing down
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = 14.dp, height = 8.dp)
                .clip(TriangleTailShape)
                .background(Color.White),
        )
    }
}

private object TriangleTailShape : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ) = androidx.compose.ui.graphics.Outline.Generic(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width / 2f, size.height)
            close()
        }
    )
}

// ── Bubble icon toggle ────────────────────────────────────────────────────────

@Composable
private fun BubbleIconToggle(enabled: Boolean, reduceMotion: Boolean = false, onToggle: (Boolean) -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue  = 0.5f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label         = "pulse",
    )

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) KoalaDark else SoftGrey)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onToggle(!enabled) },
        contentAlignment = Alignment.Center,
    ) {
        // Live dot when enabled
        if (enabled) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (reduceMotion) 0.15f else pulseAlpha * 0.15f)),
            )
        }
        Icon(
            imageVector        = if (enabled) Icons.Filled.Layers else Icons.Outlined.Layers,
            contentDescription = if (enabled) "Stop floating" else "Start floating",
            tint               = if (enabled) Color.White else MutedText,
            modifier           = Modifier.size(18.dp),
        )
    }
}

// ── Lightning icon ────────────────────────────────────────────────────────────

@Composable
private fun LightningIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bolt = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.63f, 0f)
            lineTo(w * 0.18f, h * 0.50f)
            lineTo(w * 0.47f, h * 0.50f)
            lineTo(w * 0.37f, h)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.53f, h * 0.50f)
            close()
        }
        drawPath(bolt, color = Color(0xFFFFCC00))
    }
}

// Mirrors LightningIcon — same slot, same size, but for the low-mood warning
@Composable
private fun ExclamationIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Vertical bar
        drawRoundRect(
            color         = PawWarnCoral,
            topLeft       = Offset(w * 0.36f, 0f),
            size          = Size(w * 0.28f, h * 0.58f),
            cornerRadius  = CornerRadius(w * 0.14f),
        )
        // Dot
        drawRoundRect(
            color         = PawWarnCoral,
            topLeft       = Offset(w * 0.36f, h * 0.72f),
            size          = Size(w * 0.28f, h * 0.28f),
            cornerRadius  = CornerRadius(w * 0.14f),
        )
    }
}

// ── Mood paws ─────────────────────────────────────────────────────────────────

@Composable
private fun MoodPaws(level: Float, isResting: Boolean = false, night: Boolean = false, reduceMotion: Boolean = false) {
    // Shimmer alpha: 0.85–1.0 over 1.6 s while charging; flat 1.0 on reduce-motion
    // Both bounds = 1f when reduce-motion → flat 1f with no visible flicker
    val shimmer by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue  = if (reduceMotion) 1f else 0.85f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (reduceMotion) 100_000 else 1600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "shimmerAlpha",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        repeat(5) { index ->
            val fill by animateFloatAsState(
                targetValue   = (level * 5f - index).coerceIn(0f, 1f),
                animationSpec = tween(600, delayMillis = index * 80, easing = FastOutSlowInEasing),
                label         = "paw$index",
            )
            // Active = the paw currently mid-charge; full paws stay peach
            val isActive = isResting && fill > 0.01f && fill < 0.99f
            val fillColor by animateColorAsState(
                targetValue   = if (isActive) Color(0xFFFFC947) else KoalaPeach,
                animationSpec = if (reduceMotion) snap() else tween(300),
                label         = "pawColor$index",
            )
            Box(modifier = Modifier.size(18.dp)) {
                Icon(
                    imageVector        = Icons.Filled.Pets,
                    contentDescription = null,
                    tint               = if (night) Color.White.copy(alpha = 0.25f) else SoftGrey,
                    modifier           = Modifier.fillMaxSize(),
                )
                Icon(
                    imageVector        = Icons.Filled.Pets,
                    contentDescription = null,
                    tint               = fillColor,
                    modifier           = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (isActive) shimmer else 1f }
                        .drawWithContent {
                            clipRect(top = size.height * (1f - fill)) {
                                this@drawWithContent.drawContent()
                            }
                        },
                )
            }
        }
    }
}

// ── Care shelf ────────────────────────────────────────────────────────────────

@Composable
private fun CareShelf(
    modifier: Modifier = Modifier,
    onFeedPositioned: (Offset, IntSize) -> Unit = { _, _ -> },
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onRest: () -> Unit,
    isResting: Boolean = false,
    petName: String = "",
    reduceMotion: Boolean = false,
    onWake: () -> Unit = {},
) {
    Row(
        modifier              = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .shadow(8.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        // Feed item — tracked so the fruit panel can anchor above it
        Box(modifier = Modifier.onGloballyPositioned { coords ->
            onFeedPositioned(coords.positionInRoot(), coords.size)
        }) {
            CareShelfItem(iconRes = R.drawable.ic_feed, label = "Feed", onClick = onFeed)
        }
        Box(Modifier.width(1.dp).height(44.dp).background(SoftGrey))
        CareShelfItem(iconRes = R.drawable.ic_play, label = "Play", onClick = onPlay)
        Box(Modifier.width(1.dp).height(44.dp).background(SoftGrey))
        RestCareShelfItem(
            isResting    = isResting,
            petName      = petName,
            reduceMotion = reduceMotion,
            onRest       = onRest,
            onWake       = onWake,
        )
    }
}

// ── Fruit panel ───────────────────────────────────────────────────────────────

@Composable
private fun FruitPanel(
    petId: String,
    petName: String,
    emptySlots: Set<Int>,
    liftedIndex: Int?,
    isSleeping: Boolean = false,
    onSleepTap: () -> Unit = {},
    onTilePositioned: (Int, Offset) -> Unit,
    onPickUp: (Int, Float, Float) -> Unit,
    onDrag: (Float, Float) -> Unit,
    onRelease: (Int) -> Unit,
    onCancel: () -> Unit = {},
    onTap: (Int) -> Unit,
) {
    val foods = foodsForPet(petId)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation    = 6.dp,
                shape        = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ambientColor = Color(0x14000000),
                spotColor    = Color(0x14000000),
            )
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color.White),
    ) {
        foods.forEachIndexed { index, food ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SoftGrey),
            )
            Box(
                modifier         = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                contentAlignment = Alignment.Center,
            ) {
                FoodTile(
                    food         = food,
                    petName      = petName,
                    empty        = index in emptySlots,
                    isSleeping   = isSleeping,
                    onPositioned = { pos -> onTilePositioned(index, pos) },
                    onPickUp     = { fx, fy -> onPickUp(index, fx, fy) },
                    onDrag       = onDrag,
                    onRelease    = { onRelease(index) },
                    onCancel     = onCancel,
                    onSleepTap   = onSleepTap,
                    onTap        = { onTap(index) },
                )
            }
        }
    }
}

@Composable
private fun FoodTile(
    food: FoodItem,
    petName: String,
    empty: Boolean,
    isSleeping: Boolean = false,
    onPositioned: (Offset) -> Unit,
    onPickUp: (Float, Float) -> Unit,
    onDrag: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit = {},
    onSleepTap: () -> Unit = {},
    onTap: () -> Unit,
) {
    val view       = LocalView.current
    val touchSlop  = LocalViewConfiguration.current.touchSlop
    val slopSq     = touchSlop * touchSlop
    // Keep callbacks stable inside the long-lived pointerInput coroutine
    val latestEmpty    = rememberUpdatedState(empty)
    val latestSleeping = rememberUpdatedState(isSleeping)
    val latestPickUp   = rememberUpdatedState(onPickUp)
    val latestDrag     = rememberUpdatedState(onDrag)
    val latestRelease  = rememberUpdatedState(onRelease)
    val latestCancel   = rememberUpdatedState(onCancel)
    val latestSleepTap = rememberUpdatedState(onSleepTap)
    val latestTap      = rememberUpdatedState(onTap)

    // Track tile top-left in screen coordinates for pointer→screen conversion
    var tileOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(64.dp)
            .onGloballyPositioned { coords ->
                tileOrigin = coords.positionInRoot()
                val sz = coords.size
                onPositioned(Offset(tileOrigin.x + sz.width / 2f, tileOrigin.y + sz.height / 2f))
            }
            .semantics {
                // TalkBack: double-tap routes through the same tap-to-feed path
                onClick(label = "Feed") {
                    when {
                        latestEmpty.value    -> { /* tile is empty */ }
                        latestSleeping.value -> latestSleepTap.value()
                        else                 -> latestTap.value()
                    }
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (latestEmpty.value) return@awaitEachGesture
                    if (latestSleeping.value) { latestSleepTap.value(); return@awaitEachGesture }
                    val origin = tileOrigin
                    val downX  = origin.x + down.position.x
                    val downY  = origin.y + down.position.y
                    var dragging = false
                    while (true) {
                        val event  = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val cx = origin.x + change.position.x
                        val cy = origin.y + change.position.y
                        if (!change.pressed) {
                            // Plain tap does nothing — TalkBack feeds via semantics onClick below.
                            if (dragging) {
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                                latestRelease.value()
                            }
                            break
                        }
                        if (!dragging) {
                            val dx = cx - downX; val dy = cy - downY
                            if (dx * dx + dy * dy > slopSq) {
                                // Crossed threshold → start drag
                                dragging = true
                                down.consume()
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                latestPickUp.value(downX, downY)
                            }
                        }
                        if (dragging) {
                            change.consume()
                            latestDrag.value(cx, cy)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = !empty,
            enter   = scaleIn(spring(dampingRatio = 0.45f, stiffness = 500f)) + fadeIn(tween(80)),
            exit    = fadeOut(tween(0)),
        ) {
            Image(
                painter            = painterResource(food.drawable),
                contentDescription = "Feed $petName a ${food.label}. Double-tap to feed.",
                modifier           = Modifier
                    .size(50.dp)
                    .graphicsLayer { alpha = if (isSleeping) 0.4f else 1f },
            )
        }
    }
}

@Composable
private fun CareShelfItem(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed           by interactionSource.collectIsPressedAsState()
    val scale             by animateFloatAsState(
        targetValue   = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "shelfScale",
    )

    Column(
        modifier            = Modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(vertical = 18.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Image(
            painter            = painterResource(iconRes),
            contentDescription = label,
            modifier           = Modifier.size(44.dp),
        )
        Text(
            text       = label,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 12.sp,
            color      = KoalaDark,
        )
    }
}

// ── Rest shelf item (two-state: Rest / Wake) ──────────────────────────────────

@Composable
private fun RestCareShelfItem(
    isResting: Boolean,
    petName: String,
    reduceMotion: Boolean,
    onRest: () -> Unit,
    onWake: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed           by interactionSource.collectIsPressedAsState()
    val scale             by animateFloatAsState(
        targetValue   = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "restItemScale",
    )
    // Warm amber tint when resting, transparent otherwise
    val bgTint by animateColorAsState(
        targetValue   = if (isResting) Color(0x1AFFB300) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(500),
        label         = "restBg",
    )

    Column(
        modifier            = Modifier
            .scale(scale)
            .background(bgTint)
            .clickable(interactionSource = interactionSource, indication = null) {
                if (isResting) onWake() else onRest()
            }
            .padding(vertical = 18.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // ── Icon — crossfade with rotate + scale ──────────────────────────────
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            // Moon+Zz — visible when NOT resting
            androidx.compose.animation.AnimatedVisibility(
                visible = !isResting,
                enter   = if (reduceMotion) fadeIn(tween(160))
                          else fadeIn(tween(260)) + scaleIn(initialScale = 0.55f, animationSpec = tween(300, easing = FastOutSlowInEasing)),
                exit    = if (reduceMotion) fadeOut(tween(130))
                          else fadeOut(tween(200)) + scaleOut(targetScale = 0.55f, animationSpec = tween(230, easing = FastOutSlowInEasing)),
            ) {
                val rot by transition.animateFloat(
                    transitionSpec = { if (reduceMotion) snap() else tween(300, easing = FastOutSlowInEasing) },
                    label          = "moonRot",
                ) { state ->
                    when (state) {
                        EnterExitState.PreEnter  ->  12f
                        EnterExitState.Visible   ->   0f
                        EnterExitState.PostExit  -> -12f
                    }
                }
                Image(
                    painter            = painterResource(R.drawable.ic_rest),
                    contentDescription = "Rest",
                    modifier           = Modifier.size(44.dp).graphicsLayer { rotationZ = rot },
                )
            }
            // Sunrise — visible when resting
            androidx.compose.animation.AnimatedVisibility(
                visible = isResting,
                enter   = if (reduceMotion) fadeIn(tween(160))
                          else fadeIn(tween(260)) + scaleIn(initialScale = 0.55f, animationSpec = tween(300, easing = FastOutSlowInEasing)),
                exit    = if (reduceMotion) fadeOut(tween(130))
                          else fadeOut(tween(200)) + scaleOut(targetScale = 0.55f, animationSpec = tween(230, easing = FastOutSlowInEasing)),
            ) {
                val rot by transition.animateFloat(
                    transitionSpec = { if (reduceMotion) snap() else tween(300, easing = FastOutSlowInEasing) },
                    label          = "sunRot",
                ) { state ->
                    when (state) {
                        EnterExitState.PreEnter  -> -12f
                        EnterExitState.Visible   ->   0f
                        EnterExitState.PostExit  ->  12f
                    }
                }
                Image(
                    painter            = painterResource(R.drawable.ic_wake_sunrise),
                    contentDescription = "Wake",
                    modifier           = Modifier.size(44.dp).graphicsLayer { rotationZ = rot },
                )
            }
        }

        // ── Label — vertical slide + fade ────────────────────────────────────
        AnimatedContent(
            targetState   = isResting,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(160)) togetherWith fadeOut(tween(130))
                } else {
                    val dir = if (targetState) 1 else -1
                    (slideInVertically(
                        initialOffsetY = { (it * 0.55f * dir).toInt() },
                        animationSpec  = tween(300, easing = FastOutSlowInEasing),
                    ) + fadeIn(tween(260))) togetherWith
                    (slideOutVertically(
                        targetOffsetY = { (it * 0.55f * -dir).toInt() },
                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                    ) + fadeOut(tween(200)))
                }
            },
            label = "restLabel",
        ) { resting ->
            Text(
                text       = if (resting) "Wake $petName" else "Rest",
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 12.sp,
                color      = KoalaDark,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
                softWrap   = false,
            )
        }
    }
}

// ── Floating nav bar ──────────────────────────────────────────────────────────

@Composable
internal fun FloatingNavBar(
    night: Boolean = false,
    selectedTab: Int = 0,
    onHome: () -> Unit = {},
    onSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier              = modifier
            .shadow(16.dp, RoundedCornerShape(50), ambientColor = Color(0x1A000000), spotColor = Color(0x1A000000))
            .clip(RoundedCornerShape(50))
            .background(if (night) Color.White.copy(alpha = 0.10f) else Color.White)
            .padding(horizontal = 36.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(44.dp),
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        NavBarItem(
            filledIcon   = Icons.Filled.Home,
            outlinedIcon = Icons.Outlined.Home,
            selected     = selectedTab == 0,
            night        = night,
            onClick      = onHome,
        )
        NavBarItem(
            filledIcon   = Icons.Filled.Settings,
            outlinedIcon = Icons.Outlined.Settings,
            selected     = selectedTab == 1,
            night        = night,
            onClick      = onSettings,
        )
    }
}

// ── Rest sheet ────────────────────────────────────────────────────────────────

@Composable
private fun RestSheet(
    petName: String,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit,
) {
    val untilMorning: Long = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 6); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis - System.currentTimeMillis()
    }
    var selectedMs by remember { mutableStateOf<Long?>(null) }

    val confirmIs = remember { MutableInteractionSource() }
    val confirmPressed by confirmIs.collectIsPressedAsState()
    val confirmBg by animateColorAsState(
        targetValue   = if (selectedMs != null) KoalaDark else SoftGrey,
        animationSpec = tween(220),
        label         = "confirmBg",
    )
    val confirmText by animateColorAsState(
        targetValue   = if (selectedMs != null) Color.White else MutedText,
        animationSpec = tween(220),
        label         = "confirmText",
    )
    val confirmScale by animateFloatAsState(
        targetValue   = if (confirmPressed && selectedMs != null) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "confirmScale",
    )

    Column(
        modifier            = Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x20000000), spotColor = Color(0x20000000))
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text       = "Tuck in $petName",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 20.sp,
            color      = KoalaDark,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RestChip("1 hour",        selected = selectedMs == 3_600_000L,   onClick = { selectedMs = 3_600_000L })
            RestChip("4 hours",       selected = selectedMs == 14_400_000L,  onClick = { selectedMs = 14_400_000L })
            RestChip("Until morning", selected = selectedMs == untilMorning, onClick = { selectedMs = untilMorning })
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Text(
                text       = "Cancel",
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 14.sp,
                color      = MutedText,
                modifier   = Modifier
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
            )
            Box(
                modifier = Modifier
                    .scale(confirmScale)
                    .clip(RoundedCornerShape(50))
                    .border(1.5.dp, confirmBg, RoundedCornerShape(50))
                    .background(confirmBg)
                    .clickable(
                        interactionSource = confirmIs,
                        indication        = null,
                        enabled           = selectedMs != null,
                    ) { selectedMs?.let { onSelect(it) } }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text       = "Confirm",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 15.sp,
                    color      = confirmText,
                )
            }
        }
    }
}

private fun formatCountdown(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

@Composable
private fun CountdownBubble(remainingMs: Long) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier         = Modifier.padding(horizontal = 48.dp),
    ) {
        Box(
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text       = formatCountdown(remainingMs),
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 15.sp,
                color      = KoalaDark,
                textAlign  = TextAlign.Center,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = 14.dp, height = 8.dp)
                .clip(TriangleTailShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun WakeConfirmCard(petName: String, onYes: () -> Unit, onNo: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue   = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "wakeYesScale",
    )
    Column(
        modifier            = Modifier
            .fillMaxWidth()
            .shadow(20.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
            .padding(horizontal = 28.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text       = "Wake up $petName?",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
            textAlign  = TextAlign.Center,
        )
        Text(
            text       = "They're resting so peacefully…",
            fontFamily = Nunito,
            fontSize   = 13.sp,
            color      = MutedText,
            textAlign  = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .scale(scale)
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(KoalaDark)
                .clickable(interactionSource = interactionSource, indication = null) { onYes() }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text       = "Yes, wake up",
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 15.sp,
                color      = Color.White,
            )
        }
        Text(
            text       = "Not yet",
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 14.sp,
            color      = MutedText,
            modifier   = Modifier
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onNo() }
                .padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun RestChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue   = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label         = "chipScale",
    )
    val bg by animateColorAsState(
        targetValue   = if (selected) KoalaDark else SoftGrey,
        animationSpec = tween(200),
        label         = "chipBg",
    )
    val textColor by animateColorAsState(
        targetValue   = if (selected) Color.White else KoalaDark,
        animationSpec = tween(200),
        label         = "chipTxt",
    )
    Box(
        modifier         = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text       = label,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 13.sp,
            color      = textColor,
        )
    }
}

@Composable
private fun NavBarItem(
    filledIcon: ImageVector,
    outlinedIcon: ImageVector,
    selected: Boolean,
    night: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier            = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication        = null,
            onClick           = onClick,
        ),
    ) {
        Icon(
            imageVector        = if (selected) filledIcon else outlinedIcon,
            contentDescription = null,
            tint               = if (selected) {
                                    if (night) NightHeading else KoalaDark
                                } else {
                                    if (night) NightMuted else MutedText
                                },
            modifier           = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (selected) (if (night) NightMoon else KoalaPeach) else Color.Transparent),
        )
    }
}

// ── Night sky (bedtime scene) ────────────────────────────────────────────────
// Gradient sky + twinkling stars + drifting clouds + crescent moon + the
// occasional shooting star. Fades in when the pet falls asleep at midnight.

@Composable
private fun NightSky(visible: Boolean, reduceMotion: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter   = fadeIn(tween(if (reduceMotion) 400 else 900)),
        exit    = fadeOut(tween(500)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(NightSkyTop, NightSkyBottom))),
        ) {
            // Twinkling stars — the first 9 pulse at individual rhythms,
            // the rest stay small and steady. Flat under reduce-motion.
            val infinite = rememberInfiniteTransition(label = "night_sky")
            val rmA = if (reduceMotion) 0.60f else 0.30f
            val rmB = if (reduceMotion) 0.60f else 0.95f
            val tw0 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw0")
            val tw1 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw1")
            val tw2 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw2")
            val tw3 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1750, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw3")
            val tw4 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw4")
            val tw5 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw5")
            val tw6 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw6")
            val tw7 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2450, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw7")
            val tw8 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2050, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw8")
            val tw9 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw9")
            val tw10 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw10")
            val tw11 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw11")
            val tw12 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw12")
            val tw13 by infinite.animateFloat(rmA, rmB, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), "tw13")

            // Cloud drift — slow horizontal wrap, off-screen on both ends
            val c0 by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(if (reduceMotion) 100_000 else 70_000, easing = LinearEasing)), "cloud0")
            val c1 by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(if (reduceMotion) 100_000 else 95_000, easing = LinearEasing)), "cloud1")
            val c2 by infinite.animateFloat(0f, 1f, infiniteRepeatable(tween(if (reduceMotion) 100_000 else 110_000, easing = LinearEasing)), "cloud2")

            // Shooting star — one quick sweep every ~24–42 s; never under reduce-motion
            val shoot = remember { Animatable(0f) }
            LaunchedEffect(reduceMotion) {
                if (reduceMotion) return@LaunchedEffect
                while (true) {
                    delay(Random.nextLong(24_000, 42_000))
                    shoot.animateTo(1f, tween(1_100, easing = LinearEasing))
                    shoot.snapTo(0f)
                }
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val u = size.minDimension / 420f   // scale unit for radii & strokes

                // Star layout: 14 twinklers top→mid, 8 steady fillers. The
                // upper-right zone (x .72–.95, y .05–.18) is kept clear for the moon.
                val starX = floatArrayOf(0.07f, 0.15f, 0.23f, 0.34f, 0.44f, 0.52f, 0.61f, 0.70f, 0.90f, 0.18f, 0.40f, 0.58f, 0.29f, 0.66f, 0.12f, 0.40f, 0.55f, 0.74f, 0.86f, 0.22f, 0.47f, 0.68f)
                val starY = floatArrayOf(0.07f, 0.14f, 0.05f, 0.12f, 0.08f, 0.17f, 0.06f, 0.13f, 0.22f, 0.26f, 0.30f, 0.24f, 0.38f, 0.36f, 0.24f, 0.22f, 0.32f, 0.28f, 0.34f, 0.44f, 0.44f, 0.47f)

                // Twinkling stars
                val tw = floatArrayOf(tw0, tw1, tw2, tw3, tw4, tw5, tw6, tw7, tw8, tw9, tw10, tw11, tw12, tw13)
                for (i in 0 until 14) {
                    drawCircle(
                        color  = Color.White.copy(alpha = tw[i]),
                        radius = (1.6f + (i % 4) * 0.5f) * u,
                        center = Offset(starX[i] * w, starY[i] * h),
                    )
                }
                // Small steady stars
                for (i in 14 until starX.size) {
                    drawCircle(
                        color  = Color.White.copy(alpha = 0.5f),
                        radius = 1.2f * u,
                        center = Offset(starX[i] * w, starY[i] * h),
                    )
                }

                // ── Crescent moon — true two-arc crescent, top-right ─────────
                // A larger "bite" circle overlaps the moon from the upper-left;
                // the crescent is the sliver of the moon left outside it. Both
                // edges are real circular arcs → guaranteed proper moon shape.
                val mR  = 28.dp.toPx()
                val mcx = w - 40.dp.toPx() - mR
                val mcy = 64.dp.toPx() + mR
                val biteDir = Math.toRadians(225.0)      // bite comes from upper-left
                val bR      = 1.10f * mR                 // bite circle radius
                val bx      = mcx + (0.60f * mR) * cos(biteDir).toFloat()
                val by      = mcy + (0.60f * mR) * sin(biteDir).toFloat()
                // Circle-circle intersections (moon ⊗ bite) → the two horn tips
                val ddx = bx - mcx; val ddy = by - mcy
                val dst = sqrt(ddx * ddx + ddy * ddy)
                val aL  = (dst * dst + mR * mR - bR * bR) / (2f * dst)
                val hC  = sqrt(max(0f, mR * mR - aL * aL))
                val ux  = ddx / dst; val uy = ddy / dst
                val midx = mcx + aL * ux; val midy = mcy + aL * uy
                val perx = -uy; val pery = ux
                val p1x = midx + hC * perx; val p1y = midy + hC * pery
                val p2x = midx - hC * perx; val p2y = midy - hC * pery
                fun angAt(cx0: Float, cy0: Float, x: Float, y: Float) =
                    Math.toDegrees(atan2((y - cy0).toDouble(), (x - cx0).toDouble())).toFloat()
                val aOut1 = angAt(mcx, mcy, p1x, p1y)    // horn 1 on the moon circle
                val aOut2 = angAt(mcx, mcy, p2x, p2y)    // horn 2 on the moon circle
                val bIn1  = angAt(bx, by, p2x, p2y)      // horn 2 on the bite circle
                val bIn2  = angAt(bx, by, p1x, p1y)      // horn 1 on the bite circle
                val moonPath = Path().apply {
                    // Outer edge: the long way around the moon (through right & bottom)
                    arcTo(Rect(mcx - mR, mcy - mR, mcx + mR, mcy + mR), aOut1, (aOut2 - aOut1 + 360f) % 360f, true)
                    // Inner edge: back along the bite circle, bowing through its near side
                    arcTo(Rect(bx - bR, by - bR, bx + bR, by + bR), bIn1, -((bIn1 - bIn2 + 360f) % 360f), false)
                    close()
                }
                drawPath(moonPath, NightMoon)

                // Flat cloud silhouettes — 3 puffs + rounded base
                fun drawCloud(cx: Float, cy: Float, s: Float, alpha: Float) {
                    val c = NightCloud.copy(alpha = alpha)
                    drawCircle(c, 46f * s, Offset(cx, cy))
                    drawCircle(c, 34f * s, Offset(cx - 52f * s, cy + 12f * s))
                    drawCircle(c, 30f * s, Offset(cx + 48f * s, cy + 14f * s))
                    drawRoundRect(
                        color        = c,
                        topLeft      = Offset(cx - 70f * s, cy + 6f * s),
                        size         = Size(140f * s, 40f * s),
                        cornerRadius = CornerRadius(20f * s, 20f * s),
                    )
                }
                drawCloud((c0 % 1f) * (w + 340f) - 170f, h * 0.16f, 0.9f * u, 0.55f)
                drawCloud(((c1 + 0.5f) % 1f) * (w + 420f) - 210f, h * 0.30f, 0.65f * u, 0.45f)
                drawCloud(((c2 + 0.25f) % 1f) * (w + 380f) - 190f, h * 0.44f, 0.55f * u, 0.35f)

                // Shooting star — head + fading trail
                val sp = shoot.value
                if (sp > 0.001f && sp < 0.999f) {
                    val sx = w * 0.80f; val sy = h * 0.08f
                    val dx = -w * 0.26f; val dy = h * 0.17f
                    val trail = 0.14f
                    val fade = if (sp > 0.75f) (1f - (sp - 0.75f) / 0.25f) else 1f
                    for (i in 0 until 8) {
                        val t0 = (sp - trail * i / 8f).coerceAtLeast(0f)
                        val t1 = (sp - trail * (i + 1) / 8f).coerceAtLeast(0f)
                        if (t1 >= t0) continue
                        drawLine(
                            color       = Color.White.copy(alpha = 0.85f * (1f - i / 8f) * fade),
                            start       = Offset(sx + dx * t0, sy + dy * t0),
                            end         = Offset(sx + dx * t1, sy + dy * t1),
                            strokeWidth = 2.2f * u,
                            cap         = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

// ── Big bedtime timer — replaces the care shelf while it's bedtime ───────────

@Composable
private fun WakeTimerCard(petName: String, remainingMs: Long, modifier: Modifier = Modifier) {
    Column(
        modifier            = modifier
            .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, NightCardBorder, RoundedCornerShape(28.dp))
            .padding(horizontal = 40.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "$petName wakes up in",
            fontFamily = Nunito,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 13.sp,
            color      = NightMuted,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text       = formatCountdown(remainingMs),
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 34.sp,
            color      = NightHeading,
        )
    }
}

// ── Sleep Zzz puffs — a tiny "z z" drifts up from the pet every few seconds ──

@Composable
private fun SleepZzz(modifier: Modifier = Modifier, night: Boolean, reduceMotion: Boolean) {
    val zColor = if (night) NightHeading else KoalaDark.copy(alpha = 0.45f)
    if (reduceMotion) {
        Text(
            text       = "z z",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 15.sp,
            color      = zColor.copy(alpha = 0.7f),
            modifier   = modifier,
        )
        return
    }
    var puff by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2_800); puff++ } }
    AnimatedContent(
        modifier       = modifier,
        targetState    = puff,
        transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(450)) },
        label          = "sleep_zzz",
    ) { key ->
        if (key == 0) Box(Modifier.height(26.dp)) else ZzzPuff(zColor)
    }
}

@Composable
private fun ZzzPuff(zColor: Color) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(2_300, easing = FastOutSlowInEasing)) }
    val a = rise.value
    val zAlpha = if (a < 0.12f) a / 0.12f * 0.85f else 0.85f * (1f - (a - 0.12f) / 0.88f)
    Row(
        modifier = Modifier.graphicsLayer {
            translationY = -26.dp.toPx() * a
            alpha        = zAlpha
        },
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(text = "z", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = zColor)
        Text(text = "z", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = zColor)
    }
}
