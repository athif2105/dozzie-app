package com.athif.dozzie

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athif.dozzie.ui.theme.DozzieTheme
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.delay
import kotlin.math.ceil

private val Persimmon   = Color(0xFFE8590C)
private val PillText    = Color(0xFF1F1A17)
private val PillShimmer = Color(0xFFFFFFFF).copy(alpha = 0.5f)

// Layout constants (also used in tests)
internal const val H_PAD_DP          = 14
internal const val V_PAD_DP          = 10
internal const val DOT_SIZE_DP       = 8
internal const val DOT_GAP_DP        = 8
internal const val MIN_PILL_DP       = 96
internal const val MIN_PILL_HEIGHT_DP = 40

/** Pure: max pill width in dp for screen width. */
internal fun pillMaxWidthDp(screenWidthDp: Int): Int = minOf(260, (screenWidthDp * 0.8f).toInt())

/** Pure: target pill width from content width + padding, clamped. */
internal fun pillTargetWidthDp(contentWidthDp: Int, maxPillWidthDp: Int): Int =
    (contentWidthDp + H_PAD_DP * 2).coerceIn(MIN_PILL_DP, maxPillWidthDp)

/** Pure: true when content is too wide for a single line inside the pill. */
internal fun pillNeedsWrap(contentWidthDp: Int, maxPillWidthDp: Int): Boolean =
    contentWidthDp > maxPillWidthDp - H_PAD_DP * 2

/** Pure: pill height from text height, minimum 40dp. */
internal fun pillHeightDp(textHeightDp: Int): Int = maxOf(MIN_PILL_HEIGHT_DP, textHeightDp + 2 * V_PAD_DP)

/**
 * Pure: compute pill dims from raw TextMeasurer pixel outputs.
 * Testable without Android runtime. Used as a contract for the full layout invariants.
 */
internal fun computePillDims(
    textWidthPx:  Int,
    textHeightPx: Int,
    hasDot:       Boolean,
    maxPillWidthDp: Int,
    densityPpd:   Float,   // pixels per dp (= DisplayMetrics.density)
): PillDims {
    // Ceil px→dp to avoid rounding-down clipping; +2dp horizontal slack for last glyph
    val textWidthDp  = ceil(textWidthPx  / densityPpd.toDouble()).toInt() + 2
    val textHeightDp = ceil(textHeightPx / densityPpd.toDouble()).toInt()
    val dotExtraDp   = if (hasDot) DOT_SIZE_DP + DOT_GAP_DP else 0
    val contentWidthDp = textWidthDp + dotExtraDp
    val is2Line = pillNeedsWrap(contentWidthDp, maxPillWidthDp)
    return PillDims(
        pillWidthDp  = if (is2Line) maxPillWidthDp else pillTargetWidthDp(contentWidthDp, maxPillWidthDp),
        pillHeightDp = pillHeightDp(textHeightDp),
        is2Line      = is2Line,
    )
}

/** Layout key for the current pill state. */
private data class PillStatus(val text: String, val hasDot: Boolean, val hasShimmer: Boolean)

/**
 * Pre-measured pill dimensions.
 * pillHeightDp is the TOTAL pill height (text + 2×V_PAD_DP); the clip container fills this fully
 * so the roll animation (10dp slide) has slack before the pill edge.
 */
internal data class PillDims(val pillWidthDp: Int, val pillHeightDp: Int, val is2Line: Boolean)

@Composable
internal fun BubbleStatusPill(
    circleState: CircleState,
    onClick:     () -> Unit,
    modifier:    Modifier = Modifier,
) {
    val context   = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val density   = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    val animScale = if (isPreview) 1f else remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
    }
    val animEnabled = animScale > 0f

    // Font scale capped at 1.15× for all measurements and layout
    val cappedDensity = remember(density.density, density.fontScale) {
        Density(density.density, density.fontScale.coerceAtMost(1.15f))
    }
    val textMeasurer   = rememberTextMeasurer()
    // lineHeight 1.35× + Trim.None: ensures TextMeasurer height includes full descent
    val textStyle = remember {
        TextStyle(
            fontSize    = 13.sp,
            fontWeight  = FontWeight.Medium,
            fontFamily  = Nunito,
            lineHeight  = (13 * 1.35f).sp,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim      = LineHeightStyle.Trim.None,
            ),
        )
    }
    val maxPillWidthDp = remember(screenWidthDp) { pillMaxWidthDp(screenWidthDp) }

    // Track reading stage within CircleState.Asking
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(circleState) {
        if (circleState is CircleState.Asking) {
            stage = readingStage(SystemClock.elapsedRealtime() - circleState.startedAtMs)
            val e1 = SystemClock.elapsedRealtime() - circleState.startedAtMs
            if (e1 < 8_000L)  { delay(8_000L - e1);  stage = 1 }
            val e2 = SystemClock.elapsedRealtime() - circleState.startedAtMs
            if (e2 < 15_000L) { delay(15_000L - e2); stage = 2 }
        } else {
            stage = 0
        }
    }

    // Derive current pill status from state + stage
    val status = remember(circleState, stage) {
        when (circleState) {
            is CircleState.Asking -> PillStatus(
                text       = when (stage) { 0 -> "Reading the text..."; 1 -> "Still reading, long text..."; else -> "Almost there..." },
                hasDot     = false,
                hasShimmer = true,
            )
            is CircleState.Result -> PillStatus("Translation ready", hasDot = true,  hasShimmer = false)
            is CircleState.Failed -> PillStatus(failedPillText(circleState.kind), hasDot = false, hasShimmer = false)
            else                  -> PillStatus("Reading the text...", hasDot = false, hasShimmer = true)
        }
    }

    // --- Measure first, animate after ---
    val dims = remember(status, maxPillWidthDp, cappedDensity) {
        measurePillDims(textMeasurer, status, textStyle, maxPillWidthDp, cappedDensity)
    }

    // Animate ONLY width, pill height, and corner — driven by pre-measured target.
    // animateContentSize is NOT used: it passes intermediate sizes as constraints to children.
    val animSpec: androidx.compose.animation.core.AnimationSpec<Dp> =
        if (animEnabled) tween(220, easing = FastOutSlowInEasing) else tween(0)
    val animPillWidth  by animateDpAsState(dims.pillWidthDp.dp,                      animSpec, label = "pillW")
    val animPillHeight by animateDpAsState(dims.pillHeightDp.dp,                     animSpec, label = "pillH")
    val animCorner     by animateDpAsState(if (dims.is2Line) 20.dp else 50.dp,       animSpec, label = "pillC")
    val pillShape = RoundedCornerShape(animCorner)

    // Shimmer phase: Animatable — changes drive redraw only (read in drawWithContent draw phase)
    val shimmerPhase = remember { Animatable(0f) }
    LaunchedEffect(status.text) {
        shimmerPhase.snapTo(0f)
        if (status.hasShimmer && animEnabled) {
            while (true) {
                shimmerPhase.animateTo(1f, tween(1600, easing = EaseInOut))
                shimmerPhase.snapTo(0f)
            }
        }
    }

    // Entrance: scale 0→1
    var pillVisible by remember { mutableStateOf(!animEnabled) }
    val pillScale by animateFloatAsState(
        targetValue   = if (pillVisible) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label         = "pillScale",
    )
    LaunchedEffect(Unit) { pillVisible = true }

    val slideOffsetPx = with(cappedDensity) { 10.dp.roundToPx() }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pillScale; scaleY = pillScale }
            .width(animPillWidth)
            .height(animPillHeight)                     // explicit pill height — no vertical padding needed
            .shadow(6.dp, pillShape, spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(pillShape)                            // clip content (not shadow) to rounded corners
            .background(Color.White)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            )
            .padding(horizontal = H_PAD_DP.dp),         // horizontal padding only; height handles vertical
        contentAlignment = Alignment.CenterStart,
    ) {
        // Clip container fills the WHOLE pill height: text is vertically centered inside,
        // so the 10dp roll slide has ample slack (≈10dp) before the pill edge.
        // Text is never re-measured at intermediate widths during the width animation.
        Box(
            modifier         = Modifier.fillMaxSize().clipToBounds(),
            contentAlignment = Alignment.CenterStart,
        ) {
            AnimatedContent(
                targetState   = status,
                transitionSpec = {
                    if (animEnabled) {
                        val enter = slideInVertically(tween(260)) { slideOffsetPx } + fadeIn(tween(260))
                        val exit  = slideOutVertically(tween(180)) { -slideOffsetPx } + fadeOut(tween(180))
                        enter togetherWith exit
                    } else {
                        androidx.compose.animation.EnterTransition.None togetherWith
                            androidx.compose.animation.ExitTransition.None
                    }
                },
                label = "pillContent",
            ) { s ->
                val sDims = remember(s, maxPillWidthDp, cappedDensity) {
                    measurePillDims(textMeasurer, s, textStyle, maxPillWidthDp, cappedDensity)
                }
                if (s.hasDot) {
                    PillReadyContent(animEnabled = animEnabled)
                } else {
                    PillTextContent(
                        text         = s.text,
                        hasShimmer   = s.hasShimmer && animEnabled,
                        shimmerPhase = shimmerPhase,
                        is2Line      = sDims.is2Line,
                        maxContentDp = (maxPillWidthDp - H_PAD_DP * 2).dp,
                        textStyle    = textStyle,
                    )
                }
            }
        }
    }
}

// ── Content composables ───────────────────────────────────────────────────────

@Composable
private fun PillTextContent(
    text:         String,
    hasShimmer:   Boolean,
    shimmerPhase: Animatable<Float, AnimationVector1D>,
    is2Line:      Boolean,
    maxContentDp: Dp,
    textStyle:    TextStyle,
) {
    val sizeModifier = if (is2Line) Modifier.width(maxContentDp) else Modifier.fillMaxWidth()

    // Shimmer applied only to the text layer via offscreen compositing — not the whole pill.
    // shimmerPhase.value is read inside drawWithContent (draw phase only → no recomposition per frame).
    val shimmerModifier = if (hasShimmer) {
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val phase = shimmerPhase.value          // State read in draw scope → redraw only
                val w     = size.width
                val bandW = w * 0.30f
                val cx    = (phase * 1.3f - 0.15f) * w
                drawRect(
                    brush     = Brush.linearGradient(
                        colors = listOf(Color.Transparent, PillShimmer, Color.Transparent),
                        start  = androidx.compose.ui.geometry.Offset(cx - bandW / 2f, 0f),
                        end    = androidx.compose.ui.geometry.Offset(cx + bandW / 2f, 0f),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            }
    } else Modifier

    Text(
        text     = text,
        style    = textStyle.copy(color = PillText),
        softWrap = is2Line,
        maxLines = if (is2Line) 2 else 1,
        overflow = TextOverflow.Clip,
        modifier = sizeModifier.then(shimmerModifier),
    )
}

@Composable
private fun PillReadyContent(animEnabled: Boolean) {
    var bounced by remember { mutableStateOf(false) }
    val bounceScale by animateFloatAsState(
        targetValue   = if (bounced) 1f else 0.85f,
        animationSpec = if (animEnabled && !bounced)
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        else tween(0),
        label = "readyBounce",
    )
    LaunchedEffect(Unit) { if (animEnabled) { delay(80); bounced = true } }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier          = Modifier.graphicsLayer { scaleX = bounceScale; scaleY = bounceScale },
    ) {
        Box(Modifier.size(DOT_SIZE_DP.dp).background(Persimmon, CircleShape))
        Spacer(Modifier.width(DOT_GAP_DP.dp))
        Text(
            text     = "Translation ready",
            style    = TextStyle(
                fontSize   = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = Nunito,
                color      = PillText,
                lineHeight  = (13 * 1.35f).sp,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim      = LineHeightStyle.Trim.None,
                ),
            ),
            softWrap = false,
            maxLines = 1,
        )
    }
}

// ── Pure measurement helper ───────────────────────────────────────────────────

/** Measure target pill width, pill height, and wrap decision from status text. */
private fun measurePillDims(
    measurer:       TextMeasurer,
    status:         PillStatus,
    style:          TextStyle,
    maxPillWidthDp: Int,
    density:        Density,
): PillDims {
    val maxContentDp = maxPillWidthDp - H_PAD_DP * 2

    // AnnotatedString overload is the class method, which accepts the density= param
    val r1 = measurer.measure(
        text        = AnnotatedString(status.text),
        style       = style,
        softWrap    = false,
        maxLines    = 1,
        constraints = Constraints(),
        density     = density,
    )

    return computePillDims(
        textWidthPx    = r1.size.width,
        textHeightPx   = r1.size.height,
        hasDot         = status.hasDot,
        maxPillWidthDp = maxPillWidthDp,
        densityPpd     = density.density,
    ).let { dims ->
        if (dims.is2Line) {
            // Re-measure at constrained width to get accurate 2-line height
            val maxCpx = with(density) { maxContentDp.dp.roundToPx() }
            val r2 = measurer.measure(
                text        = AnnotatedString(status.text),
                style       = style,
                softWrap    = true,
                maxLines    = 2,
                constraints = Constraints(maxWidth = maxCpx),
                density     = density,
            )
            dims.copy(pillHeightDp = pillHeightDp(ceil(with(density) { r2.size.height.toDp() }.value.toDouble()).toInt()))
        } else dims
    }
}

private fun failedPillText(kind: AskFailureKind): String = when (kind) {
    is AskFailureKind.NoNetwork     -> "No connection — tap to retry"
    is AskFailureKind.ServerWaking  -> "Server waking up — tap to retry"
    is AskFailureKind.RateLimited   -> "Need a moment — tap to retry"
    is AskFailureKind.UpstreamError -> "Couldn't read that, tap to retry"
}

// ── Compose Previews ──────────────────────────────────────────────────────────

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

// scale 1.0
@Preview(name = "Reading 1.0",          widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillReading10()      = DozzieTheme { BubbleStatusPill(makeAskingState(0),         onClick = {}) }
@Preview(name = "Still reading 1.0",   widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillStill10()        = DozzieTheme { BubbleStatusPill(makeAskingState(9_000L),    onClick = {}) }
@Preview(name = "Almost there 1.0",    widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillAlmost10()       = DozzieTheme { BubbleStatusPill(makeAskingState(16_000L),   onClick = {}) }
@Preview(name = "Ready 1.0",           widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillReady10()        = DozzieTheme { BubbleStatusPill(makeResultState(),           onClick = {}) }
@Preview(name = "Failed NoNetwork 1.0",    widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillNetwork10()      = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.NoNetwork),     onClick = {}) }
@Preview(name = "Failed ServerWaking 1.0", widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillWaking10()       = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.ServerWaking),  onClick = {}) }
@Preview(name = "Failed RateLimited 1.0",  widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillRate10()         = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.RateLimited),   onClick = {}) }
@Preview(name = "Failed Upstream 1.0",     widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillUpstream10()     = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.UpstreamError), onClick = {}) }

// scale 1.5
@Preview(name = "Reading 1.5",         widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillReading15()      = DozzieTheme { BubbleStatusPill(makeAskingState(0),         onClick = {}) }
@Preview(name = "Still reading 1.5",   widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillStill15()        = DozzieTheme { BubbleStatusPill(makeAskingState(9_000L),    onClick = {}) }
@Preview(name = "Almost there 1.5",    widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillAlmost15()       = DozzieTheme { BubbleStatusPill(makeAskingState(16_000L),   onClick = {}) }
@Preview(name = "Ready 1.5",           widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillReady15()        = DozzieTheme { BubbleStatusPill(makeResultState(),           onClick = {}) }
@Preview(name = "Failed NoNetwork 1.5",    widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillNetwork15()      = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.NoNetwork),     onClick = {}) }
@Preview(name = "Failed ServerWaking 1.5", widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillWaking15()       = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.ServerWaking),  onClick = {}) }
@Preview(name = "Failed Upstream 1.5",     widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillUpstream15()     = DozzieTheme { BubbleStatusPill(makeFailedState(AskFailureKind.UpstreamError), onClick = {}) }

// descender-heavy: check g, y, p, j, q are fully visible and last glyph is not clipped
@Preview(name = "Descenders 1.0",  widthDp = 320, heightDp = 60) @Composable
private fun PreviewPillDescenders10() = DozzieTheme {
    Box(
        modifier = Modifier
            .width(220.dp).height(MIN_PILL_HEIGHT_DP.dp)
            .background(Color.White, RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .padding(horizontal = H_PAD_DP.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            "gypjq long ready Tamil: தமிழ்",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = Nunito, color = PillText,
                lineHeight = (13 * 1.35f).sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
@Preview(name = "Descenders 1.5",  widthDp = 320, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillDescenders15() = DozzieTheme {
    Box(
        modifier = Modifier
            .width(220.dp).height(MIN_PILL_HEIGHT_DP.dp)
            .background(Color.White, RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .padding(horizontal = H_PAD_DP.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            "gypjq long ready Tamil: தமிழ்",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = Nunito, color = PillText,
                lineHeight = (13 * 1.35f).sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// mid-roll simulation: two texts overlapping at ±5dp, 50% alpha — verify descenders are visible
@Preview(name = "Mid-roll descenders 1.0", widthDp = 280, heightDp = 60) @Composable
private fun PreviewPillMidRoll10() = DozzieTheme {
    Box(
        modifier = Modifier
            .width(220.dp).height(MIN_PILL_HEIGHT_DP.dp)
            .background(Color.White, RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .clipToBounds()
            .padding(horizontal = H_PAD_DP.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = Nunito,
            lineHeight = (13 * 1.35f).sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
        val density = LocalDensity.current
        val offset  = with(density) { 5.dp.toPx() }
        Text("Still reading, long text...", style = style.copy(color = PillText.copy(alpha = 0.5f)),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = -offset })
        Text("Almost there...", style = style.copy(color = PillText.copy(alpha = 0.5f)),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = offset })
    }
}

// near-edge — pill must not overflow
@Preview(name = "Still reading narrow 1.0", widthDp = 200, heightDp = 60) @Composable
private fun PreviewPillNarrow10()       = DozzieTheme { BubbleStatusPill(makeAskingState(9_000L),    onClick = {}) }
@Preview(name = "Still reading narrow 1.5", widthDp = 200, heightDp = 80, fontScale = 1.5f) @Composable
private fun PreviewPillNarrow15()       = DozzieTheme { BubbleStatusPill(makeAskingState(9_000L),    onClick = {}) }
