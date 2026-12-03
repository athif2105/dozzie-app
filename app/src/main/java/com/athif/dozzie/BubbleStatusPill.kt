package com.athif.dozzie

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateContentSize
import com.athif.dozzie.ui.theme.DozzieTheme
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.delay

private val Persimmon   = Color(0xFFE8590C)
private val PillText    = Color(0xFF1F1A17)
private val PillShimmer = Color(0xFFFFFFFF).copy(alpha = 0.5f)

/** Pure function: max pill width in dp for a given screen width, testable without Android. */
internal fun pillMaxWidthDp(screenWidthDp: Int): Int = minOf(260, (screenWidthDp * 0.8f).toInt())

/**
 * Small white pill shown next to the bubble when a session is minimized.
 *
 * Shows:
 *  - Asking(minimized=true) → shimmer "Reading the text..." → rolls at 8 s, 15 s
 *  - Result(minimized=true) → "Translation ready" with persimmon dot + one bounce
 *  - Failed(minimized=true) → failure-specific error text
 */
@Composable
internal fun BubbleStatusPill(
    circleState: CircleState,
    onClick:     () -> Unit,
    modifier:    Modifier = Modifier,
) {
    val context    = LocalContext.current
    val isPreview  = LocalInspectionMode.current
    val density    = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    val animScale = if (isPreview) 1f else remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
    }
    val animEnabled = animScale > 0f

    val maxPillWidth: Dp = pillMaxWidthDp(screenWidthDp).dp

    // Track line count from inner text composables to animate corner radius
    var lineCount by remember { mutableIntStateOf(1) }
    val cornerDp by animateDpAsState(
        targetValue   = if (lineCount > 1) 20.dp else 50.dp,
        animationSpec = tween(200),
        label         = "pillCorner",
    )
    val pillShape = RoundedCornerShape(cornerDp)

    // Entrance: scale 0→1
    var pillVisible by remember { mutableStateOf(!animEnabled) }
    val pillScale by animateFloatAsState(
        targetValue   = if (pillVisible) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label         = "pillScale",
    )
    LaunchedEffect(Unit) { pillVisible = true }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pillScale; scaleY = pillScale }
            .animateContentSize(animationSpec = tween(200, easing = FastOutSlowInEasing))
            .widthIn(min = 96.dp, max = maxPillWidth)
            .shadow(6.dp, pillShape, spotColor = Color.Black.copy(alpha = 0.18f))
            .background(Color.White, pillShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))
        ) {
            when (val cs = circleState) {
                is CircleState.Asking -> ReadingPillContent(
                    startedAtMs       = cs.startedAtMs,
                    animEnabled       = animEnabled,
                    onLineCountChange = { lineCount = it },
                )
                is CircleState.Result -> ReadyPillContent(
                    animEnabled       = animEnabled,
                    onLineCountChange = { lineCount = it },
                )
                is CircleState.Failed -> Text(
                    text       = failedPillText(cs.kind),
                    color      = PillText,
                    fontSize   = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = Nunito,
                    maxLines   = 2,
                    onTextLayout = { lineCount = it.lineCount },
                )
                else -> {} // should not happen while pill is shown
            }
        }
    }
}

private fun failedPillText(kind: AskFailureKind): String = when (kind) {
    is AskFailureKind.NoNetwork     -> "No connection — tap to retry"
    is AskFailureKind.ServerWaking  -> "Server waking up — tap to retry"
    is AskFailureKind.RateLimited   -> "Need a moment — tap to retry"
    is AskFailureKind.UpstreamError -> "Couldn't read that, tap to retry"
}

@Composable
private fun ReadingPillContent(
    startedAtMs: Long,
    animEnabled: Boolean,
    onLineCountChange: (Int) -> Unit,
) {
    val initialStage = readingStage(SystemClock.elapsedRealtime() - startedAtMs)
    var stage by remember { mutableIntStateOf(initialStage) }
    LaunchedEffect(startedAtMs) {
        val elapsed = SystemClock.elapsedRealtime() - startedAtMs
        if (elapsed < 8_000L) { delay(8_000L - elapsed); stage = 1 }
        val elapsed2 = SystemClock.elapsedRealtime() - startedAtMs
        if (elapsed2 < 15_000L) { delay(15_000L - elapsed2); stage = 2 }
    }

    val shimmerTransition = rememberInfiniteTransition(label = "pillShimmer")
    val shimmerProgress by shimmerTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 1f,
        animationSpec = if (animEnabled)
            infiniteRepeatable(tween(1600, easing = androidx.compose.animation.core.EaseInOut), RepeatMode.Restart)
        else
            infiniteRepeatable(tween(Int.MAX_VALUE), RepeatMode.Restart),
        label = "shimmerProg",
    )
    val slideOffsetPx = with(LocalDensity.current) { 10.dp.roundToPx() }
    val stageText = when (stage) {
        0    -> "Reading the text..."
        1    -> "Still reading, long text..."
        else -> "Almost there..."
    }

    Box(
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .let { m ->
                if (animEnabled) m.drawWithContent {
                    drawContent()
                    val w     = size.width
                    val bandW = w * 0.30f
                    val cx    = (shimmerProgress * 1.3f - 0.15f) * w
                    drawRect(
                        brush     = Brush.linearGradient(
                            colors = listOf(Color.Transparent, PillShimmer, Color.Transparent),
                            start  = androidx.compose.ui.geometry.Offset(cx - bandW / 2f, 0f),
                            end    = androidx.compose.ui.geometry.Offset(cx + bandW / 2f, 0f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                } else m
            },
    ) {
        AnimatedContent(
            targetState  = stageText,
            transitionSpec = {
                if (animEnabled)
                    (slideInVertically(tween(260)) { slideOffsetPx } + fadeIn(tween(260)))
                        .togetherWith(slideOutVertically(tween(180)) { -slideOffsetPx } + fadeOut(tween(180)))
                else
                    androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            },
            label = "pillText",
        ) { text ->
            Text(
                text         = text,
                color        = PillText,
                fontSize     = 13.sp,
                fontWeight   = FontWeight.Medium,
                fontFamily   = Nunito,
                maxLines     = 2,
                onTextLayout = { onLineCountChange(it.lineCount) },
            )
        }
    }
}

@Composable
private fun ReadyPillContent(
    animEnabled: Boolean,
    onLineCountChange: (Int) -> Unit,
) {
    var bounced by remember { mutableStateOf(false) }
    val bounceScale by animateFloatAsState(
        targetValue   = if (bounced) 1f else 0.85f,
        animationSpec = if (animEnabled && !bounced)
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        else tween(0),
        label = "readyBounce",
    )
    LaunchedEffect(Unit) {
        if (animEnabled) {
            delay(80)
            bounced = true
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier          = Modifier.graphicsLayer { scaleX = bounceScale; scaleY = bounceScale },
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(Persimmon, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text         = "Translation ready",
            color        = PillText,
            fontSize     = 13.sp,
            fontWeight   = FontWeight.Medium,
            fontFamily   = Nunito,
            maxLines     = 2,
            onTextLayout = { onLineCountChange(it.lineCount) },
        )
    }
}

// ── Compose previews ──────────────────────────────────────────────────────────

private fun makeAskingState(minsAgo: Long = 0) = CircleState.Asking(
    shot        = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    crop        = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    rect        = PixelRect(0, 0, 100, 100),
    minimized   = true,
    startedAtMs = SystemClock.elapsedRealtime() - minsAgo,
)

private fun makeResultState() = CircleState.Result(
    shot      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    crop      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    rect      = PixelRect(0, 0, 100, 100),
    response  = AskResponse(original = null, english = "Done", meaning = null, reply = "Done", headline = null),
    minimized = true,
)

private fun makeFailedState(kind: AskFailureKind = AskFailureKind.NoNetwork) = CircleState.Failed(
    shot      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    crop      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    rect      = PixelRect(0, 0, 100, 100),
    kind      = kind,
    minimized = true,
)

// fontScale 1.0 —————————————————————————————————————————————————
@Preview(name = "Reading 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillReading10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(0), onClick = {}) }

@Preview(name = "Still reading 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillStillReading10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(9_000L), onClick = {}) }

@Preview(name = "Almost there 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillAlmostThere10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(16_000L), onClick = {}) }

@Preview(name = "Ready 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillReady10() = DozzieTheme { BubbleStatusPill(circleState = makeResultState(), onClick = {}) }

@Preview(name = "Failed NoNetwork 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillFailedNetwork10() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.NoNetwork), onClick = {}) }

@Preview(name = "Failed ServerWaking 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillFailedWaking10() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.ServerWaking), onClick = {}) }

@Preview(name = "Failed RateLimited 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillFailedRate10() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.RateLimited), onClick = {}) }

@Preview(name = "Failed UpstreamError 1.0", widthDp = 300, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillFailedUpstream10() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.UpstreamError), onClick = {}) }

// fontScale 1.5 —————————————————————————————————————————————————
@Preview(name = "Reading 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillReading15() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(0), onClick = {}) }

@Preview(name = "Still reading 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillStillReading15() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(9_000L), onClick = {}) }

@Preview(name = "Almost there 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillAlmostThere15() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(16_000L), onClick = {}) }

@Preview(name = "Ready 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillReady15() = DozzieTheme { BubbleStatusPill(circleState = makeResultState(), onClick = {}) }

@Preview(name = "Failed NoNetwork 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillFailedNetwork15() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.NoNetwork), onClick = {}) }

@Preview(name = "Failed ServerWaking 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillFailedWaking15() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.ServerWaking), onClick = {}) }

@Preview(name = "Failed UpstreamError 1.5", widthDp = 300, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillFailedUpstream15() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(AskFailureKind.UpstreamError), onClick = {}) }

// near-edge previews (narrow viewport to simulate left/right edges)
@Preview(name = "Still reading narrow 1.0", widthDp = 200, heightDp = 60, fontScale = 1.0f)
@Composable private fun PreviewPillNarrow10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(9_000L), onClick = {}) }

@Preview(name = "Still reading narrow 1.5", widthDp = 200, heightDp = 80, fontScale = 1.5f)
@Composable private fun PreviewPillNarrow15() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(9_000L), onClick = {}) }
