package com.athif.dozzie

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawWithContent
import com.athif.dozzie.ui.theme.DozzieTheme
import com.athif.dozzie.ui.theme.Nunito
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Persimmon   = Color(0xFFE8590C)
private val PillText    = Color(0xFF1F1A17)
private val PillShimmer = Color(0xFFFFFFFF).copy(alpha = 0.5f)

/**
 * Small white pill shown next to the bubble when a session is minimized.
 *
 * Shows:
 *  - Asking(minimized=true) → shimmer "Reading the text..." → rolls at 8 s, 15 s
 *  - Result(minimized=true) → "Translation ready" with persimmon dot + one bounce
 *  - Failed(minimized=true) → "Couldn't read that, tap to retry"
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

    val animScale = if (isPreview) 1f else remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
    }
    val animEnabled = animScale > 0f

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
            .shadow(6.dp, RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.18f))
            .background(Color.White, RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))
        ) {
            when (val cs = circleState) {
                is CircleState.Asking -> ReadingPillContent(
                    startedAtMs  = cs.startedAtMs,
                    animEnabled  = animEnabled,
                )
                is CircleState.Result -> ReadyPillContent(animEnabled = animEnabled)
                is CircleState.Failed -> Text(
                    text       = "Couldn't read that, tap to retry",
                    color      = PillText,
                    fontSize   = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = Nunito,
                    maxLines   = 1,
                )
                else -> {} // should not happen while pill is shown
            }
        }
    }
}

@Composable
private fun ReadingPillContent(startedAtMs: Long, animEnabled: Boolean) {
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
                text       = text,
                color      = PillText,
                fontSize   = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = Nunito,
                maxLines   = 1,
            )
        }
    }
}

@Composable
private fun ReadyPillContent(animEnabled: Boolean) {
    // One bounce animation for the "Translation ready" state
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
        Spacer(Modifier.width(6.dp))
        Text(
            text       = "Translation ready",
            color      = PillText,
            fontSize   = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = Nunito,
            maxLines   = 1,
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

private fun makeFailedState() = CircleState.Failed(
    shot      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    crop      = android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888),
    rect      = PixelRect(0, 0, 100, 100),
    kind      = AskFailureKind.NoNetwork,
    minimized = true,
)

@Preview(name = "Reading 1.0", widthDp = 220, heightDp = 56, fontScale = 1.0f)
@Composable private fun PreviewPillReading10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(0), onClick = {}) }

@Preview(name = "Reading 1.5", widthDp = 220, heightDp = 56, fontScale = 1.5f)
@Composable private fun PreviewPillReading15() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(0), onClick = {}) }

@Preview(name = "Still reading 1.0", widthDp = 220, heightDp = 56, fontScale = 1.0f)
@Composable private fun PreviewPillStillReading10() = DozzieTheme { BubbleStatusPill(circleState = makeAskingState(9_000L), onClick = {}) }

@Preview(name = "Ready 1.0", widthDp = 220, heightDp = 56, fontScale = 1.0f)
@Composable private fun PreviewPillReady10() = DozzieTheme { BubbleStatusPill(circleState = makeResultState(), onClick = {}) }

@Preview(name = "Ready 1.5", widthDp = 220, heightDp = 56, fontScale = 1.5f)
@Composable private fun PreviewPillReady15() = DozzieTheme { BubbleStatusPill(circleState = makeResultState(), onClick = {}) }

@Preview(name = "Failed 1.0", widthDp = 220, heightDp = 56, fontScale = 1.0f)
@Composable private fun PreviewPillFailed10() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(), onClick = {}) }

@Preview(name = "Failed 1.5", widthDp = 220, heightDp = 56, fontScale = 1.5f)
@Composable private fun PreviewPillFailed15() = DozzieTheme { BubbleStatusPill(circleState = makeFailedState(), onClick = {}) }
