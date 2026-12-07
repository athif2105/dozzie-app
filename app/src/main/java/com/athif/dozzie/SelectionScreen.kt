package com.athif.dozzie

import android.graphics.Bitmap
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import android.widget.Toast
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Velocity
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.KoalaPeach
import com.athif.dozzie.ui.theme.Nunito
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ── SelectionScreen ───────────────────────────────────────────────────────────

/**
 * Full-screen frozen-screenshot overlay with a freehand circle-to-select canvas.
 *
 * The [shot] bitmap is drawn using a computed [DstRect] so view-space pointer
 * coordinates map back to bitmap pixels through the exact inverse transform.
 *
 * [paddingPx] and [minSizePx] are already converted to physical pixels by
 * the caller (from dp via LocalDensity).
 */
@Composable
internal fun SelectionScreen(
    shot:         Bitmap,
    onCancel:     () -> Unit,
    onCircleDone: (PixelRect) -> Unit,
) {
    val context   = LocalContext.current
    val view      = LocalView.current
    val density   = LocalDensity.current
    val scope     = rememberCoroutineScope()
    val paddingPx = with(density) { 16.dp.toPx() }
    val minSizePx = with(density) { 48.dp.toPx() }

    // Lazily computed once layout is known
    var dstRect  by remember { mutableStateOf(DstRect(0f, 0f, 0f, 0f)) }

    // Drawing state: path + mutable points list updated on HandlerThread
    val path          = remember(shot) { Path() }
    val points        = remember(shot) { mutableListOf<ViewPoint>() }
    var strokeTick    by remember(shot) { mutableIntStateOf(0) }
    var strokeLocked  by remember(shot) { mutableStateOf(false) }
    var tinyHint      by remember { mutableStateOf(false) }
    var hintVisible   by remember { mutableStateOf(true) }

    val hintAlpha by animateFloatAsState(
        targetValue   = if (hintVisible) 1f else 0f,
        animationSpec = tween(150),
        label         = "hintAlpha",
    )

    // Build ImageBitmap once per shot to avoid per-frame allocations
    val shotImageBitmap = remember(shot) { shot.asImageBitmap() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ── Layer 1: frozen screenshot ────────────────────────────────────────
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    // Compute dstRect on first layout and after any change
                    val origin = IntArray(2)
                    view.getLocationOnScreen(origin)
                    val wm = context.getSystemService(WindowManager::class.java)
                    val displayBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        wm.maximumWindowMetrics.bounds
                    } else {
                        val dm = android.util.DisplayMetrics()
                        @Suppress("DEPRECATION")
                        wm.defaultDisplay.getRealMetrics(dm)
                        android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
                    }
                    dstRect = computeDstRect(
                        viewWidth      = it.size.width,
                        viewHeight     = it.size.height,
                        bitmapWidth    = shot.width,
                        bitmapHeight   = shot.height,
                        windowOriginX  = origin[0],
                        windowOriginY  = origin[1],
                        displayWidth   = displayBounds.width(),
                        displayHeight  = displayBounds.height(),
                    )
                },
        ) {
            if (dstRect.width > 0f) {
                drawImage(
                    image    = shotImageBitmap,
                    dstOffset = IntOffset(dstRect.left.roundToInt(), dstRect.top.roundToInt()),
                    dstSize   = IntSize(dstRect.width.roundToInt(), dstRect.height.roundToInt()),
                )
                // Subtle dim
                drawRect(Color.Black.copy(alpha = 0.28f))
            }
        }

        // ── Layer 2: drawing canvas ────────────────────────────────────────────
        val tick = strokeTick          // read in composition scope → triggers redraw
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(shot) {
                    awaitEachGesture {
                        // Suspend here — awaitFirstDown yields the main thread until a finger lands.
                        // The strokeLocked check must come AFTER this suspend point, not before it;
                        // putting it before caused awaitEachGesture to spin without ever suspending
                        // once strokeLocked was true, starving the main thread (infinite ANR loop).
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (strokeLocked) return@awaitEachGesture
                        down.consume()
                        hintVisible = false

                        val gestureStartMs = android.os.SystemClock.elapsedRealtime()
                        android.util.Log.d("DozzieCircle", "[down] thread=${Thread.currentThread().name} t=0ms")

                        // Reset for a new stroke
                        path.reset()
                        points.clear()
                        var lastPt: Offset? = null
                        var eventCount = 0

                        fun addPt(p: Offset) {
                            if (lastPt == null) {
                                path.moveTo(p.x, p.y)
                            } else {
                                val mid = Offset(
                                    (lastPt!!.x + p.x) / 2f,
                                    (lastPt!!.y + p.y) / 2f,
                                )
                                path.quadraticTo(lastPt!!.x, lastPt!!.y, mid.x, mid.y)
                            }
                            lastPt = p
                            points.add(ViewPoint(p.x, p.y))
                            strokeTick++
                        }

                        addPt(down.position)

                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            eventCount++
                            val histCount = change.historical.size
                            // Historical points for sub-frame accuracy
                            for (h in change.historical) addPt(h.position)
                            addPt(change.position)
                            if (eventCount % 30 == 0) {
                                android.util.Log.d("DozzieCircle",
                                    "[move] events=$eventCount pts=${points.size} lastHistCount=$histCount " +
                                    "thread=${Thread.currentThread().name} dt=${android.os.SystemClock.elapsedRealtime() - gestureStartMs}ms")
                            }
                        } while (true)

                        val liftMs = android.os.SystemClock.elapsedRealtime()
                        android.util.Log.d("DozzieCircle",
                            "[up] events=$eventCount totalPts=${points.size} " +
                            "thread=${Thread.currentThread().name} dt=${liftMs - gestureStartMs}ms")

                        // Finger lifted
                        val t0crop = android.os.SystemClock.elapsedRealtime()
                        val rect = cropFromPoints(
                            points    = points.toList(),
                            dstRect   = dstRect,
                            bitmapWidth  = shot.width,
                            bitmapHeight = shot.height,
                            paddingPx    = paddingPx,
                            minSizePx    = minSizePx,
                        )
                        android.util.Log.d("DozzieCircle",
                            "[crop] result=$rect dt=${android.os.SystemClock.elapsedRealtime() - t0crop}ms")

                        if (rect != null) {
                            strokeLocked = true
                            strokeTick++
                            android.util.Log.d("DozzieCircle", "[launch delay400] thread=${Thread.currentThread().name}")
                            scope.launch {
                                delay(400)           // briefly show circle before transitioning
                                android.util.Log.d("DozzieCircle",
                                    "[onCircleDone call] thread=${Thread.currentThread().name} dt=${android.os.SystemClock.elapsedRealtime() - gestureStartMs}ms")
                                onCircleDone(rect)
                            }
                        } else {
                            tinyHint = true
                            hintVisible = true
                            path.reset(); points.clear(); strokeTick++
                            scope.launch { delay(2500L); tinyHint = false }
                        }
                    }
                },
        ) {
            if (tick >= 0 && !path.isEmpty) {
                val strokeWidthPx = 4.dp.toPx()
                val glowWidthPx   = 10.dp.toPx()
                // Glow (dark shadow underneath — no BlurMaskFilter)
                drawPath(
                    path  = path,
                    color = Color.Black.copy(alpha = 0.35f),
                    style = Stroke(
                        width = glowWidthPx,
                        cap   = StrokeCap.Round,
                        join  = StrokeJoin.Round,
                    ),
                )
                // Main stroke
                drawPath(
                    path  = path,
                    color = KoalaPeach,
                    style = Stroke(
                        width = strokeWidthPx,
                        cap   = StrokeCap.Round,
                        join  = StrokeJoin.Round,
                    ),
                )
            }
        }

        // ── Layer 3: hint text, cancel button, tiny-scribble message ──────────
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // X button — top-end, 48dp+ touch target, solid white circle
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .size(48.dp)
                    .shadow(4.dp, CircleShape)
                    .background(Color.White, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = onCancel,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector        = Icons.Filled.Close,
                    contentDescription = "Cancel",
                    tint               = Color(0xFF111111),
                    modifier           = Modifier.size(22.dp),
                )
            }

            // Hint pill — solid white, below X button, fades out when drawing starts
            if (!strokeLocked && hintAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 68.dp)
                        .graphicsLayer { alpha = hintAlpha }
                        .shadow(6.dp, RoundedCornerShape(50.dp))
                        .background(Color.White, RoundedCornerShape(50.dp))
                        .border(1.dp, OrangeBorder, RoundedCornerShape(50.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(
                        text       = "Circle what you want me to read",
                        color      = Color(0xFF111111),
                        fontSize   = 15.sp,
                        fontFamily = Nunito,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        textAlign  = TextAlign.Center,
                        maxLines   = 2,
                        overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }

            // Tiny-scribble hint at bottom
            if (tinyHint) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 100.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text       = "Draw a bigger circle! 🐾",
                        color      = Color.White,
                        fontSize   = 14.sp,
                        fontFamily = Nunito,
                    )
                }
            }
        }
    }
}

// ── CroppedPreviewScreen ──────────────────────────────────────────────────────

/**
 * Full-screen preview of the cropped region.
 *
 * TODO: replace with the translate flow — this screen is temporary.
 */
@Composable
internal fun CroppedPreviewScreen(
    crop:        Bitmap,
    onTranslate: () -> Unit,
    onRedraw:    () -> Unit,
    onClose:     () -> Unit,
) {
    val cropImageBitmap = remember(crop) { crop.asImageBitmap() }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        android.util.Log.d("DozzieCircle", "[CroppedPreviewScreen composed] crop=${crop.width}x${crop.height} thread=${Thread.currentThread().name}")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = {},  // absorb taps
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Crop at natural size, centred
        androidx.compose.foundation.Canvas(
            modifier = Modifier.fillMaxSize(),
        ) {
            val scale = minOf(
                size.width  / cropImageBitmap.width,
                size.height / cropImageBitmap.height,
            )
            val dw = (cropImageBitmap.width  * scale).roundToInt()
            val dh = (cropImageBitmap.height * scale).roundToInt()
            val ox = ((size.width  - dw) / 2f).roundToInt()
            val oy = ((size.height - dh) / 2f).roundToInt()
            drawImage(
                image     = cropImageBitmap,
                dstOffset = IntOffset(ox, oy),
                dstSize   = IntSize(dw, dh),
            )
        }

        // Buttons and TODO label
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Text(
                text     = "TODO: temporary preview",
                color    = Color.Yellow,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 16.dp),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp, start = 16.dp, end = 16.dp),
            ) {
                // Translate (primary)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(KoalaPeach)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onTranslate,
                        )
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                ) {
                    Text(
                        text       = "Translate",
                        color      = Color.White,
                        fontSize   = 16.sp,
                        fontFamily = Fredoka,
                    )
                }
                Spacer(Modifier.width(12.dp))
                // Redraw
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onRedraw,
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text       = "Redraw",
                        color      = Color.White,
                        fontSize   = 16.sp,
                        fontFamily = Fredoka,
                    )
                }
                Spacer(Modifier.width(12.dp))
                // Close
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onClose,
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text       = "Close",
                        color      = Color.White,
                        fontSize   = 16.sp,
                        fontFamily = Fredoka,
                    )
                }
            }
        }
    }
}

// ── TranslateOverlay (Phase 1 = Asking, Phase 2 = Result) ────────────────────
//
// Shows the frozen screenshot full-screen. The circled region gets an orange
// border. While /ask is running (phase=Asking) the border pulses and a chip
// says "Reading the text". When the result arrives the scan-line reveal plays
// and the opaque panel fades in with the English text word-by-word.

private val OrangeBorder  = Color(0xFFE8714A)
private val OrangeScan    = Color(0xFFFFB08F)
private val PanelBg       = Color(0xFF0D0D0D)
private val PanelText     = Color(0xFFFFFFFF)
private val BottomBarBg   = Color(0xFF1C1C1C)   // kept for reference; bars now use glass
private val GlassDark     = Color(0xFF111111)
private val GlassSecondary = Color(0xFF555555)

/**
 * Asking-state overlay: frozen screenshot + dimmed background + pulsing orange
 * border + reading scan line + white pill at the bottom.
 *
 * @param shot           Full-screen frozen bitmap.
 * @param rect           Bitmap-pixel rect of the circled region.
 * @param isServerWaking Pass true when a cold-start warm-up is in progress.
 * @param onCancel       Called when the user taps the stop circle.
 * @param onMinimize     Called when the user taps Minimize, swipes down, or taps outside.
 */
@Composable
internal fun TranslateOverlay(
    shot:           Bitmap,
    rect:           PixelRect,
    petId:          String  = "koala",
    isServerWaking: Boolean = false,
    startedAtMs:    Long    = android.os.SystemClock.elapsedRealtime(),
    onCancel:       () -> Unit,
    onMinimize:     () -> Unit = {},
) {
    val density  = LocalDensity.current
    val context  = LocalContext.current
    val view     = LocalView.current

    // Check whether system animations are disabled.
    val animScale = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }
    val animEnabled = animScale > 0f

    // ── dstRect: maps bitmap px → view px ────────────────────────────────────
    var dstRect by remember { mutableStateOf(DstRect(0f, 0f, 0f, 0f)) }
    val shotImageBitmap = remember(shot) { shot.asImageBitmap() }

    // ── Status text stages (driven by startedAtMs so timer survives minimize/reopen) ──
    val initialStage = readingStage(android.os.SystemClock.elapsedRealtime() - startedAtMs)
    var readingStage by remember { mutableIntStateOf(initialStage) }
    val statusText = when {
        isServerWaking    -> "Waking up the server, one moment..."
        readingStage == 0 -> "Reading the text..."
        readingStage == 1 -> "Still reading, long text..."
        else              -> "Almost there..."
    }

    LaunchedEffect(startedAtMs) {
        val elapsed = android.os.SystemClock.elapsedRealtime() - startedAtMs
        if (elapsed < 8_000L) {
            delay(8_000L - elapsed)
            readingStage = 1
        }
        val elapsed2 = android.os.SystemClock.elapsedRealtime() - startedAtMs
        if (elapsed2 < 15_000L) {
            delay(15_000L - elapsed2)
            readingStage = 2
        }
    }

    // Shimmer sweep across status text: 0→1 over 1.6s, ease-in-out loop.
    val shimmerTransition = rememberInfiniteTransition(label = "shimmer")
    val shimmerProgress by shimmerTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 1f,
        animationSpec = if (animEnabled)
            infiniteRepeatable(tween(1600, easing = EaseInOut), RepeatMode.Restart)
        else
            infiniteRepeatable(tween(Int.MAX_VALUE), RepeatMode.Restart),
        label = "shimmerProg",
    )
    // Pulsing ring on stop circle: scale 1.0→1.35, alpha 0.25→0.0, 1.8s loop.
    val ringTransition = rememberInfiniteTransition(label = "ring")
    val ringScale by ringTransition.animateFloat(
        initialValue  = 1.0f,
        targetValue   = 1.35f,
        animationSpec = if (animEnabled)
            infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart)
        else
            infiniteRepeatable(tween(Int.MAX_VALUE), RepeatMode.Restart),
        label = "ringScale",
    )
    val ringAlpha by ringTransition.animateFloat(
        initialValue  = 0.25f,
        targetValue   = 0.0f,
        animationSpec = if (animEnabled)
            infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart)
        else
            infiniteRepeatable(tween(Int.MAX_VALUE), RepeatMode.Restart),
        label = "ringAlpha",
    )
    val slideOffsetPx = with(density) { 10.dp.roundToPx() }

    // ── Pulse + reading scan loop (Phase 1 only) ─────────────────────────────
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue  = 1.00f,
        targetValue   = 1.012f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "pulseScale",
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue  = 0.85f,
        targetValue   = 1.00f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label         = "pulseAlpha",
    )
    // 0→1 looping scan inside the region while reading; 3000ms ease-in-out per sweep.
    val readingScanProgress by pulseTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(
            tween(3000, easing = androidx.compose.animation.core.EaseInOut),
            RepeatMode.Restart,
        ),
        label         = "readingScan",
    )
    // ── Pill entrance: fades in + slides up 12dp over 250ms ──────────────────
    var pillVisible by remember { mutableStateOf(!animEnabled) }
    val pillAlpha by animateFloatAsState(
        targetValue   = if (pillVisible) 1f else 0f,
        animationSpec = tween(250),
        label         = "pillAlpha",
    )
    val pillOffsetDp by animateFloatAsState(
        targetValue   = if (pillVisible) 0f else 12f,
        animationSpec = tween(250),
        label         = "pillOffset",
    )
    LaunchedEffect(Unit) { pillVisible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ── Layer 1: frozen screenshot + dim outside region ───────────────────
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    val origin = IntArray(2)
                    view.getLocationOnScreen(origin)
                    val wm = context.getSystemService(WindowManager::class.java)
                    val displayBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        wm.maximumWindowMetrics.bounds
                    } else {
                        val dm = android.util.DisplayMetrics()
                        @Suppress("DEPRECATION")
                        wm.defaultDisplay.getRealMetrics(dm)
                        android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
                    }
                    dstRect = computeDstRect(
                        viewWidth     = it.size.width,
                        viewHeight    = it.size.height,
                        bitmapWidth   = shot.width,
                        bitmapHeight  = shot.height,
                        windowOriginX = origin[0],
                        windowOriginY = origin[1],
                        displayWidth  = displayBounds.width(),
                        displayHeight = displayBounds.height(),
                    )
                },
        ) {
            if (dstRect.width > 0f) {
                drawImage(
                    image     = shotImageBitmap,
                    dstOffset = IntOffset(dstRect.left.roundToInt(), dstRect.top.roundToInt()),
                    dstSize   = IntSize(dstRect.width.roundToInt(), dstRect.height.roundToInt()),
                )
                // 50% dim over the whole screenshot
                drawRect(Color.Black.copy(alpha = 0.50f))
            }
        }

        // ── Layer 2: region border + scan line + panel (drawn in Canvas) ──────
        if (dstRect.width > 0f) {
            val regionBorderDp  = 2.dp
            val panelPaddingDp  = 6.dp
            val borderRadiusDp  = 20.dp
            val scanLineDp      = 3.dp

            // Map PixelRect → view coords via dstRect
            val scaleX = dstRect.width  / shot.width
            val scaleY = dstRect.height / shot.height
            val viewLeft   = dstRect.left + rect.left   * scaleX
            val viewTop    = dstRect.top  + rect.top    * scaleY
            val viewRight  = dstRect.left + rect.right  * scaleX
            val viewBottom = dstRect.top  + rect.bottom * scaleY

            val borderWidthPx = with(density) { regionBorderDp.toPx() }
            val panelPadPx    = with(density) { panelPaddingDp.toPx() }
            val cornerPx      = with(density) { borderRadiusDp.toPx() }
            val scanWidthPx   = with(density) { scanLineDp.toPx() }

            val panelLeft   = viewLeft   - panelPadPx
            val panelTop    = viewTop    - panelPadPx
            val panelRight  = viewRight  + panelPadPx
            val panelBottom = viewBottom + panelPadPx

            val borderColor = OrangeBorder.copy(alpha = pulseAlpha)
            val borderScale = if (animEnabled) pulseScale else 1f

            val trailDpPx = with(density) { 24.dp.toPx() }

            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = (panelLeft + panelRight) / 2f
                val cy = (panelTop  + panelBottom) / 2f
                val halfW = (panelRight  - panelLeft) / 2f * borderScale
                val halfH = (panelBottom - panelTop)  / 2f * borderScale
                val bLeft   = cx - halfW
                val bTop    = cy - halfH
                val bRight  = cx + halfW
                val bBottom = cy + halfH

                // Orange border around region
                drawRoundRect(
                    color        = borderColor,
                    topLeft      = Offset(bLeft, bTop),
                    size         = Size(bRight - bLeft, bBottom - bTop),
                    cornerRadius = CornerRadius(cornerPx),
                    style        = Stroke(width = borderWidthPx),
                )

                if (animEnabled) {
                    // Looping reading scan: faint trail + bright scan line, clipped to region.
                    val regionH = panelBottom - panelTop
                    val scanY   = panelTop + regionH * readingScanProgress
                    clipRect(left = panelLeft, top = panelTop, right = panelRight, bottom = panelBottom) {
                        // Trail above the line
                        val trailTop = scanY - trailDpPx
                        if (trailTop < scanY) {
                            drawRect(
                                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        OrangeScan.copy(alpha = 0f),
                                        OrangeScan.copy(alpha = 0.15f),
                                    ),
                                    startY = trailTop,
                                    endY   = scanY,
                                ),
                                topLeft = Offset(panelLeft, trailTop.coerceAtLeast(panelTop)),
                                size    = Size(panelRight - panelLeft, (scanY - trailTop.coerceAtLeast(panelTop)).coerceAtLeast(0f)),
                            )
                        }
                        // Scan line
                        drawLine(
                            color       = OrangeScan,
                            start       = Offset(panelLeft,  scanY),
                            end         = Offset(panelRight, scanY),
                            strokeWidth = scanWidthPx,
                        )
                    }
                }

            }

        }

        // ── Layer 2.5: tap-outside + swipe-down = minimize ───────────────────
        val swipeDragState = remember { mutableStateOf(0f) }
        val swipeThreshPx  = with(density) { 80.dp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(remember(swipeThreshPx) {
                    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                        override fun onPostScroll(
                            consumed: androidx.compose.ui.geometry.Offset,
                            available: androidx.compose.ui.geometry.Offset,
                            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                        ): androidx.compose.ui.geometry.Offset {
                            if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y > 0) {
                                swipeDragState.value = (swipeDragState.value + available.y).coerceAtLeast(0f)
                                return androidx.compose.ui.geometry.Offset(0f, available.y)
                            }
                            return androidx.compose.ui.geometry.Offset.Zero
                        }
                        override suspend fun onPreFling(available: Velocity): Velocity {
                            return if (swipeDragState.value >= swipeThreshPx) {
                                onMinimize(); available
                            } else {
                                swipeDragState.value = 0f; Velocity.Zero
                            }
                        }
                    }
                })
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null,
                ) { onMinimize() },
        )

        // ── Layer 3: reading pill + minimize button ───────────────────────────
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Minimize (top-right, below statusBar + 28dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = 20.dp),
            ) {
                MinimizeButton(onClick = onMinimize)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 28.dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .graphicsLayer {
                        alpha        = pillAlpha
                        translationY = with(density) { pillOffsetDp.dp.toPx() }
                    }
                    .shadow(
                        elevation = 12.dp,
                        shape     = RoundedCornerShape(50),
                        spotColor = Color.Black.copy(alpha = 0.30f),
                    )
                    .background(Color.White, RoundedCornerShape(50)),
            ) {
                // Status text: shimmer overlay + AnimatedContent slide transition, font scale ≤1.15×
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 22.dp, end = 60.dp)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            if (animEnabled) {
                                val w     = size.width
                                val bandW = w * 0.30f
                                val cx    = (shimmerProgress * 1.3f - 0.15f) * w
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, ShimmerHighlight, Color.Transparent),
                                        start  = androidx.compose.ui.geometry.Offset(cx - bandW / 2f, 0f),
                                        end    = androidx.compose.ui.geometry.Offset(cx + bandW / 2f, 0f),
                                    ),
                                    blendMode = BlendMode.SrcAtop,
                                )
                            }
                        },
                ) {
                    AnimatedContent(
                        targetState  = statusText,
                        transitionSpec = {
                            if (animEnabled) {
                                (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { slideOffsetPx } +
                                 fadeIn(tween(260, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                 slideOutVertically(tween(180)) { -slideOffsetPx } + fadeOut(tween(180)))
                            } else {
                                EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "statusText",
                    ) { text ->
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalDensity provides androidx.compose.ui.unit.Density(
                                density   = density.density,
                                fontScale = density.fontScale.coerceAtMost(1.15f),
                            )
                        ) {
                            Text(
                                text       = text,
                                color      = SheetText,
                                fontSize   = 17.sp,
                                fontFamily = Nunito,
                                maxLines   = 1,
                                overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Stop circle — 44dp visual inside 48dp touch target, 8dp from right
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onCancel,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // Pulsing ring behind the circle: persimmon, 25% opacity, scales 1.0→1.35, 1.8s
                    if (animEnabled) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .graphicsLayer {
                                    scaleX = ringScale
                                    scaleY = ringScale
                                    alpha  = ringAlpha
                                }
                                .background(Color(0xFFC2502C), CircleShape),
                        )
                    }
                    Box(
                        modifier         = Modifier
                            .size(44.dp)
                            .background(Color(0xFFC2502C), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        // White filled rounded square stop icon (16dp)
                        Canvas(modifier = Modifier.size(16.dp)) {
                            drawRoundRect(
                                color        = Color.White,
                                cornerRadius = CornerRadius(3.dp.toPx()),
                                size         = this.size,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── ReadingPill previews ──────────────────────────────────────────────────────

@androidx.compose.ui.tooling.preview.Preview(
    name        = "Reading 360dp 1.0×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.0f,
)
@androidx.compose.ui.tooling.preview.Preview(
    name        = "Reading 360dp 1.5×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.5f,
)
@androidx.compose.ui.tooling.preview.Preview(
    name        = "Reading 411dp 1.0×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 411,
    fontScale   = 1.0f,
)
@Composable
private fun PreviewReadingPill_Reading() = PreviewPill("Reading the text...")

@androidx.compose.ui.tooling.preview.Preview(
    name        = "Still reading 360dp 1.0×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.0f,
)
@androidx.compose.ui.tooling.preview.Preview(
    name        = "Still reading 360dp 1.5×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.5f,
)
@Composable
private fun PreviewReadingPill_StillReading() = PreviewPill("Still reading, long text...")

@androidx.compose.ui.tooling.preview.Preview(
    name        = "Waking server 360dp 1.0×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.0f,
)
@androidx.compose.ui.tooling.preview.Preview(
    name        = "Waking server 360dp 1.5×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.5f,
)
@Composable
private fun PreviewReadingPill_Waking() = PreviewPill("Waking up the server, one moment...")

@androidx.compose.ui.tooling.preview.Preview(
    name        = "Error 360dp 1.0×",
    showBackground = true,
    backgroundColor = 0xFF000000,
    widthDp     = 360,
    fontScale   = 1.0f,
)
@Composable
private fun PreviewReadingPill_Error() = PreviewPill("No network connection. Check and retry.")

@Composable
private fun PreviewPill(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .background(Color(0xFF222222)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, bottom = 28.dp)
                .fillMaxWidth()
                .height(60.dp)
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.30f))
                .background(Color.White, RoundedCornerShape(50)),
        ) {
            Text(
                text       = text,
                color      = SheetText,
                fontSize   = 17.sp,
                fontFamily = Nunito,
                maxLines   = 1,
                overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier   = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 22.dp, end = 60.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .size(44.dp)
                    .background(Color(0xFFC2502C), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawRoundRect(color = Color.White, cornerRadius = CornerRadius(3.dp.toPx()), size = this.size)
                }
            }
        }
    }
}


// ── ResultScreen ─────────────────────────────────────────────────────────────
//
// Layout: frozen screenshot + 50% dim, Minimize pill top-right, white sheet
// (up to 70% screen height, swipe-to-dismiss), input pill below the sheet.

private val SheetBg       = Color(0xFFFFFFFF)
private val SheetText     = Color(0xFF1F1A17)
private val SheetCaption  = Color(0xFF6F665E)
private val GrabberColor  = Color(0xFFD6D1CB)
private val IconStroke      = Color(0xFFE8590C)
private val Gray9A          = Color(0xFF9A9189)
private val ShimmerHighlight = Color(0xFF787370)  // SheetText + ~35% brightness for shimmer band

// ── Pure reading-stage helper (unit-testable, clock-free) ────────────────────

/** Returns the reading stage (0/1/2) for a given elapsed time since ask started. */
fun readingStage(elapsedMs: Long): Int = when {
    elapsedMs < 8_000L  -> 0
    elapsedMs < 15_000L -> 1
    else                -> 2
}

// ── Pure text helpers ─────────────────────────────────────────────────────────

private val QUOTE_CHARS = setOf('"', '“', '”', '‘', '’', '\'')

private fun stripQuotes(text: String): String =
    text.trim().trimStart { it in QUOTE_CHARS }.trimEnd { it in QUOTE_CHARS }.trim()

/** Returns (title, body) after applying headline and quote-stripping. */
private fun extractTitleBody(headline: String?, english: String): Pair<String?, String> {
    val stripped = stripQuotes(english.trim())
    if (!headline.isNullOrBlank()) {
        val title = stripQuotes(headline.trim())
        var body = stripped
        if (body.startsWith(title)) body = body.removePrefix(title).trimStart('\n', '\r', ' ')
        return Pair(title.takeIf { it.isNotBlank() }, body)
    }
    val lines = stripped.lines().filter { it.isNotBlank() }
    return if (lines.size >= 2 && lines[0].length < 100) {
        Pair(stripQuotes(lines[0]), stripQuotes(lines.drop(1).joinToString("\n")))
    } else {
        Pair(null, stripped)
    }
}

// ── Shared composables ────────────────────────────────────────────────────────

@Composable
private fun MinimizeButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(38.dp)
            .shadow(4.dp, RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.20f))
            .background(Color.White, RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick,
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = Icons.Outlined.ExpandMore,
                contentDescription = "Minimize",
                tint               = SheetText,
                modifier           = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text       = "Minimize",
                color      = SheetText,
                fontSize   = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = Nunito,
            )
        }
    }
}


@Composable
internal fun FollowUpInputPill(
    modifier:       Modifier = Modifier,
    inFlight:       Boolean = false,
    cooldownActive: Boolean = false,
    editingText:    String? = null,
    onSend:         (String) -> Unit = {},
    onStop:         () -> Unit = {},
    onCancelEdit:   () -> Unit = {},
) {
    var text    by remember { mutableStateOf("") }
    val hasText = text.isNotBlank()
    val canSend = hasText && !inFlight && !cooldownActive && text.length <= 1000
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(editingText) {
        if (editingText != null) {
            text = editingText
            delay(50L)
            focusRequester.requestFocus()
        }
    }

    Column(modifier = modifier) {
        // "Editing message" chip — reserves no space when hidden (AnimatedVisibility)
        AnimatedVisibility(visible = editingText != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text       = "Editing message",
                    fontSize   = 12.sp,
                    fontFamily = Nunito,
                    color      = SheetCaption,
                    modifier   = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { onCancelEdit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "Cancel editing", tint = SheetCaption, modifier = Modifier.size(14.dp))
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.30f))
                .background(Color.White, RoundedCornerShape(50)),
        ) {
            BasicTextField(
                value         = text,
                onValueChange = {
                    if (it.length <= 1000) text = it
                },
                singleLine    = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Send,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSend = { if (canSend) { onSend(text.trim()); text = "" } },
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = Nunito,
                    fontSize   = 16.sp,
                    color      = SheetText,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(OrangeBorder),
                modifier    = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 22.dp, end = 60.dp)
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (!hasText) {
                            Text(
                                text       = "Ask Dozzie about this",
                                color      = SheetCaption,
                                fontSize   = 16.sp,
                                fontFamily = Nunito,
                                maxLines   = 1,
                            )
                        }
                        inner()
                    }
                },
            )
            if (text.length > 900) {
                Text(
                    text     = "${text.length}/1000",
                    color    = if (text.length >= 1000) Color.Red else SheetCaption,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 56.dp, bottom = 6.dp),
                )
            }
            // Send / stop / mic button — stop is always enabled
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .size(40.dp)
                    .background(
                        if (inFlight || canSend) OrangeBorder else Color(0xFF9FABB9),
                        CircleShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        enabled           = inFlight || canSend,
                    ) {
                        when {
                            inFlight -> onStop()
                            canSend  -> { onSend(text.trim()); text = "" }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = when {
                        inFlight -> "stop"
                        hasText  -> "send"
                        else     -> "mic"
                    },
                    transitionSpec = {
                        androidx.compose.animation.fadeIn(tween(150)) togetherWith
                            androidx.compose.animation.fadeOut(tween(150))
                    },
                    label = "sendMicSwap",
                ) { state ->
                    when (state) {
                        "stop" -> Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(Color.White, RoundedCornerShape(2.dp)),
                        )
                        "send" -> Icon(
                            imageVector        = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint               = Color.White,
                            modifier           = Modifier.size(18.dp),
                        )
                        else   -> Icon(
                            imageVector        = Icons.Outlined.Mic,
                            contentDescription = "Mic",
                            tint               = Color.White,
                            modifier           = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPetAvatar(petId: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        when (petId) {
            "otter"    -> OtterHeadAvatar(Modifier.fillMaxSize())
            "capybara" -> CapybaraHeadAvatar(Modifier.fillMaxSize())
            "fox"      -> FoxHeadAvatar(Modifier.fillMaxSize())
            else       -> KoalaHeadAvatar(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ActionIconButton(
    icon:               androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint:               Color,
    onClick:            () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun ThinkingDots() {
    val transition = rememberInfiniteTransition(label = "thinking")
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        for (i in 0..2) {
            val scale by transition.animateFloat(
                initialValue  = 0.6f,
                targetValue   = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation   = tween(400, delayMillis = i * 150, easing = FastOutSlowInEasing),
                    repeatMode  = RepeatMode.Reverse,
                ),
                label = "dot$i",
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .background(SheetCaption, CircleShape),
            )
        }
    }
}

/** Visual variant for [ChatBubble]. [Sheet] = white result sheet style; [HomeGlass] = floating home chat. */
internal enum class ChatBubbleStyle { Sheet, HomeGlass }

@Composable
internal fun ChatBubble(
    item:              ChatItem,
    petId:             String,
    chatSpeakingTtsId: Int?,
    chatSpeakerHs:     HighlightState?,
    animEnabled:       Boolean,
    speaker:           DozzieSpeaker?,
    onRetryFollowUp:   (String) -> Unit,
    onSpeakBubble:     (Int, String) -> Unit,
    isLatestAssistant: Boolean = false,
    isLatestUser:      Boolean = false,
    inFlight:          Boolean = false,
    cooldownActive:    Boolean = false,
    onCopy:            (String) -> Unit = {},
    onRegen:           () -> Unit = {},
    onRate:            (Int, Rating) -> Unit = { _, _ -> },
    onEdit:            () -> Unit = {},
    nowMs:             Long = 0L,
    style:             ChatBubbleStyle = ChatBubbleStyle.Sheet,
    isCardOpen:        Boolean = false,
    onToggleCard:      () -> Unit = {},
    onCloseCard:       () -> Unit = {},
    use24h:            Boolean = false,
    revealFinished:    Boolean = false,
    onRevealFinished:  () -> Unit = {},
) {
    if (style == ChatBubbleStyle.HomeGlass) {
        HomeGlassBubble(
            item              = item,
            petId             = petId,
            chatSpeakingTtsId = chatSpeakingTtsId,
            chatSpeakerHs     = chatSpeakerHs,
            animEnabled       = animEnabled,
            speaker           = speaker,
            onRetryFollowUp   = onRetryFollowUp,
            onSpeakBubble     = onSpeakBubble,
            isLatestAssistant = isLatestAssistant,
            isLatestUser      = isLatestUser,
            inFlight          = inFlight,
            cooldownActive    = cooldownActive,
            onCopy            = onCopy,
            onRegen           = onRegen,
            onRate            = onRate,
            onEdit            = onEdit,
            nowMs             = nowMs,
            isCardOpen        = isCardOpen,
            onToggleCard      = onToggleCard,
            onCloseCard       = onCloseCard,
            use24h            = use24h,
            revealFinished    = revealFinished,
            onRevealFinished  = onRevealFinished,
        )
        return
    }
    when (item) {
        is ChatItem.UserMsg -> {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                Text(
                    text       = item.text,
                    color      = Color.White,
                    fontSize   = 15.sp,
                    fontFamily = Nunito,
                    lineHeight  = 22.sp,
                    modifier   = Modifier
                        .background(OrangeBorder, RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .widthIn(max = 260.dp),
                )
                if (isLatestUser && !inFlight) {
                    Row(
                        modifier = Modifier.padding(end = 2.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        var copied by remember { mutableStateOf(false) }
                        LaunchedEffect(copied) { if (copied) { delay(1500L); copied = false } }
                        ActionIconButton(
                            icon               = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (copied) "Copied" else "Copy",
                            tint               = SheetCaption,
                            onClick            = { onCopy(item.text); copied = true },
                        )
                        ActionIconButton(
                            icon               = Icons.Outlined.Edit,
                            contentDescription = "Edit message",
                            tint               = SheetCaption,
                            onClick            = onEdit,
                        )
                    }
                }
            }
        }
        is ChatItem.AssistantMsg -> {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier          = Modifier.fillMaxWidth(),
            ) {
                SmallPetAvatar(
                    petId    = petId,
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                val isSpeaking   = chatSpeakingTtsId == item.ttsId
                val shouldReveal = shouldAnimateReveal(item.animate, revealFinished, animEnabled)
                val actionAlpha by animateFloatAsState(
                    targetValue   = if (shouldReveal) 0f else 1f,
                    animationSpec = tween(if (shouldReveal) 0 else 200),
                    label         = "sheetActionFade",
                )
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFF5F3F0), RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .widthIn(max = 260.dp),
                    ) {
                        AnimatedReplyText(
                            text          = item.text,
                            ttsId         = item.ttsId,
                            animate       = shouldReveal,
                            isSpeaking    = isSpeaking,
                            chatSpeakerHs = chatSpeakerHs,
                            onFinished    = onRevealFinished,
                            fontSize      = 15.sp,
                            lineHeight    = 22.sp,
                            color         = Color.Unspecified,
                            fontFamily    = Nunito,
                        )
                    }
                    Box {
                        Row(
                            modifier = Modifier
                                .alpha(actionAlpha)
                                .padding(start = 2.dp, top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            var copied by remember { mutableStateOf(false) }
                            LaunchedEffect(copied) { if (copied) { delay(1500L); copied = false } }
                            ActionIconButton(
                                icon               = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                                contentDescription = if (copied) "Copied" else "Copy",
                                tint               = SheetCaption,
                                onClick            = { onCopy(item.text); copied = true },
                            )
                            if (speaker != null) {
                                ActionIconButton(
                                    icon               = if (isSpeaking) Icons.AutoMirrored.Outlined.VolumeOff
                                                         else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop reading" else "Read aloud",
                                    tint               = if (isSpeaking) OrangeBorder else SheetCaption,
                                    onClick            = { onSpeakBubble(item.ttsId, item.text) },
                                )
                            }
                            ActionIconButton(
                                icon               = if (item.rating == Rating.UP) Icons.Filled.ThumbUp
                                                     else Icons.Outlined.ThumbUp,
                                contentDescription = "Thumbs up",
                                tint               = if (item.rating == Rating.UP) OrangeBorder else SheetCaption,
                                onClick            = { onRate(item.ttsId, toggleRating(item.rating, Rating.UP)) },
                            )
                            ActionIconButton(
                                icon               = if (item.rating == Rating.DOWN) Icons.Filled.ThumbDown
                                                     else Icons.Outlined.ThumbDown,
                                contentDescription = "Thumbs down",
                                tint               = if (item.rating == Rating.DOWN) OrangeBorder else SheetCaption,
                                onClick            = { onRate(item.ttsId, toggleRating(item.rating, Rating.DOWN)) },
                            )
                            if (isLatestAssistant && !inFlight && !cooldownActive) {
                                ActionIconButton(
                                    icon               = Icons.Outlined.Refresh,
                                    contentDescription = "Regenerate",
                                    tint               = SheetCaption,
                                    onClick            = onRegen,
                                )
                            }
                            if (nowMs > 0L && item.createdAtMs > 0L) {
                                Text(
                                    text       = replyAgeLabel(item.createdAtMs, nowMs),
                                    fontSize   = 11.sp,
                                    fontFamily = Nunito,
                                    color      = SheetCaption.copy(alpha = 0.6f),
                                    maxLines   = 1,
                                    modifier   = Modifier.padding(start = 2.dp),
                                )
                            }
                        }
                        if (shouldReveal) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                    ) {},
                            )
                        }
                    }
                }
            }
        }
        is ChatItem.Thinking -> {
            var showStillThinking by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(8_000L); showStillThinking = true }
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier          = Modifier.fillMaxWidth(),
            ) {
                SmallPetAvatar(
                    petId    = petId,
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(Color(0xFFF5F3F0), RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Column {
                        if (animEnabled) ThinkingDots()
                        else Text("…", fontSize = 15.sp, fontFamily = Nunito, color = SheetCaption)
                        // Alpha-only toggle: space is always reserved so there is no layout jump
                        Text(
                            text       = "Still thinking, this can take a moment.",
                            fontSize   = 12.sp,
                            fontFamily = Nunito,
                            color      = SheetCaption,
                            modifier   = Modifier.alpha(if (showStillThinking) 1f else 0f),
                        )
                    }
                }
            }
        }
        is ChatItem.ErrorMsg -> {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier          = Modifier.fillMaxWidth(),
            ) {
                SmallPetAvatar(
                    petId    = petId,
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                val errorText = when (item.kind) {
                    is FollowUpErrorKind.Cooldown   -> "Give me a second…"
                    is FollowUpErrorKind.DailyLimit -> "You've used today's questions. Come back tomorrow."
                    is FollowUpErrorKind.NoNetwork  -> "I can't connect. Check your internet and try again?"
                    is FollowUpErrorKind.Slow       -> "Dozzie is taking too long. Try again?"
                    is FollowUpErrorKind.Busy       -> "Dozzie's brain is busy right now. Try again?"
                }
                Column {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFF5F3F0), RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .widthIn(max = 260.dp),
                    ) {
                        Text(
                            text       = errorText,
                            color      = SheetCaption,
                            fontSize   = 14.sp,
                            fontFamily = Nunito,
                            lineHeight  = 20.sp,
                        )
                    }
                    if (item.retryQuestion != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text     = "Retry",
                            color    = OrangeBorder,
                            fontSize = 13.sp,
                            fontFamily = Nunito,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                ) { onRetryFollowUp(item.retryQuestion) },
                        )
                    }
                }
            }
        }
    }
}

// ── HomeGlass bubble — home-chat variant (no avatar, white card, tap-reveal card) ──

internal object HomeChatType {
    val msgText    = 18.sp;  val msgLine     = 28.sp
    val inputText  = 18.sp
    val chipLabel  = 16.sp
    val timeLabel  = 12.sp
    val cardBtn    = 15.sp
    val cardMin    = 210.dp
    val stillThink = 14.sp
    val errorText  = 16.sp
    val drawerTitle  = 17.sp
    val drawerGroup  = 13.sp
    val drawerSearch = 17.sp
    val drawerEmpty  = 16.sp
    val drawerRename = 17.sp
}

private val HomeGlassIconTint = Color(0xFF8A94A0)

@Composable
private fun AnimatedReplyText(
    text:          String,
    ttsId:         Int,
    animate:       Boolean,
    isSpeaking:    Boolean,
    chatSpeakerHs: HighlightState?,
    onFinished:    () -> Unit,
    fontSize:      androidx.compose.ui.unit.TextUnit,
    lineHeight:    androidx.compose.ui.unit.TextUnit,
    color:         Color = KoalaDark,
    fontFamily:    androidx.compose.ui.text.font.FontFamily? = null,
    modifier:      Modifier = Modifier,
) {
    val wordCount = remember(text) {
        var c = 0; var i = 0
        while (i < text.length) {
            while (i < text.length && text[i].isWhitespace()) i++
            if (i < text.length) { while (i < text.length && !text[i].isWhitespace()) i++; c++ }
        }
        c.coerceAtLeast(1)
    }
    var visibleWords by remember(text) { mutableIntStateOf(if (!animate || isSpeaking) Int.MAX_VALUE else 1) }
    LaunchedEffect(animate, isSpeaking, text) {
        if (!animate || isSpeaking) {
            visibleWords = Int.MAX_VALUE
            return@LaunchedEffect
        }
        while (visibleWords < wordCount) {
            delay(revealDelayMs(wordCount))
            visibleWords++
        }
        onFinished()
    }
    DisposableEffect(ttsId) {
        onDispose { if (visibleWords < wordCount) onFinished() }
    }
    val displayText = if (visibleWords >= wordCount) text else revealPrefix(text, visibleWords)
    val hs = if (isSpeaking) chatSpeakerHs else null
    Text(
        text       = buildHighlightedSegment(displayText, 0, hs),
        fontSize   = fontSize,
        lineHeight  = lineHeight,
        color      = color,
        fontFamily = fontFamily,
        softWrap   = true,
        modifier   = modifier,
    )
}

@Composable
private fun HomeGlassBubble(
    item:              ChatItem,
    petId:             String,
    chatSpeakingTtsId: Int?,
    chatSpeakerHs:     HighlightState?,
    animEnabled:       Boolean,
    speaker:           DozzieSpeaker?,
    onRetryFollowUp:   (String) -> Unit,
    onSpeakBubble:     (Int, String) -> Unit,
    isLatestAssistant: Boolean,
    isLatestUser:      Boolean,
    inFlight:          Boolean,
    cooldownActive:    Boolean,
    onCopy:            (String) -> Unit,
    onRegen:           () -> Unit,
    onRate:            (Int, Rating) -> Unit,
    onEdit:            () -> Unit,
    nowMs:             Long,
    isCardOpen:        Boolean,
    onToggleCard:      () -> Unit,
    onCloseCard:       () -> Unit,
    use24h:            Boolean,
    revealFinished:    Boolean = false,
    onRevealFinished:  () -> Unit = {},
) {
    when (item) {
        is ChatItem.UserMsg -> {
            var localCopied by remember { mutableStateOf(false) }
            LaunchedEffect(localCopied) { if (localCopied) { delay(1500L); localCopied = false; onCloseCard() } }
            Column(
                modifier            = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.80f)
                        .wrapContentWidth(Alignment.End),
                ) {
                    Text(
                        text       = item.text,
                        color      = Color.White,
                        fontSize   = HomeChatType.msgText,
                        fontFamily = Nunito,
                        lineHeight  = HomeChatType.msgLine,
                        softWrap    = true,
                        modifier   = Modifier
                            .background(
                                if (isCardOpen) OrangeBorder.copy(alpha = 0.85f) else OrangeBorder,
                                RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp),
                            )
                            .then(if (isCardOpen) Modifier.border(2.dp, OrangeBorder.copy(alpha = 0.5f), RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp)) else Modifier)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication        = null,
                            ) { onToggleCard() }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }
                // Tap card — appears below (or above when isLatestUser and near bottom)
                AnimatedVisibility(
                    visible = isCardOpen,
                    enter   = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f), animationSpec = tween(140)),
                    exit    = fadeOut(tween(100)),
                ) {
                    val dateLabel = formatMsgDateTime(item.createdAtMs, nowMs, use24h)
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .widthIn(min = HomeChatType.cardMin)
                            .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = Color(0x1A000000), spotColor = Color(0x26000000))
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(0.5.dp, Color(0xFFE3E7EC), RoundedCornerShape(14.dp)),
                    ) {
                        Column {
                            if (dateLabel != null) {
                                Text(
                                    text       = dateLabel,
                                    fontSize   = 12.sp,
                                    fontFamily = Nunito,
                                    color      = HomeGlassIconTint,
                                    modifier   = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color     = Color(0x14000000),
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                // Copy button
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(topStart = if (dateLabel == null) 14.dp else 0.dp, bottomStart = 14.dp))
                                        .background(Color(0xFFF5F6F8))
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            onCopy(item.text); localCopied = true
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector        = if (localCopied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            tint               = HomeGlassIconTint,
                                            modifier           = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text       = if (localCopied) "Copied" else "Copy",
                                            fontSize   = HomeChatType.cardBtn,
                                            fontFamily = Nunito,
                                            fontWeight = FontWeight.Medium,
                                            color      = KoalaDark,
                                        )
                                    }
                                }
                                // Edit button (only on latest user, when not inFlight)
                                if (isLatestUser && !inFlight) {
                                    Box(
                                        modifier = Modifier
                                            .width(0.5.dp)
                                            .heightIn(min = 44.dp)
                                            .background(Color(0x14000000)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(topEnd = if (dateLabel == null) 14.dp else 0.dp, bottomEnd = 14.dp))
                                            .background(Color(0xFFF5F6F8))
                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                onCloseCard(); onEdit()
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector        = Icons.Outlined.Edit,
                                                contentDescription = null,
                                                tint               = HomeGlassIconTint,
                                                modifier           = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text       = "Edit",
                                                fontSize   = HomeChatType.cardBtn,
                                                fontFamily = Nunito,
                                                fontWeight = FontWeight.Medium,
                                                color      = KoalaDark,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        is ChatItem.AssistantMsg -> {
            val isSpeaking   = chatSpeakingTtsId == item.ttsId
            val shouldReveal = shouldAnimateReveal(item.animate, revealFinished, animEnabled)
            val actionAlpha by animateFloatAsState(
                targetValue   = if (shouldReveal) 0f else 1f,
                animationSpec = tween(if (shouldReveal) 0 else 200),
                label         = "actionFade",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (shouldReveal) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { onRevealFinished() } else Modifier,
                    ),
            ) {
                AnimatedReplyText(
                    text          = item.text,
                    ttsId         = item.ttsId,
                    animate       = shouldReveal,
                    isSpeaking    = isSpeaking,
                    chatSpeakerHs = chatSpeakerHs,
                    onFinished    = onRevealFinished,
                    fontSize      = HomeChatType.msgText,
                    lineHeight    = HomeChatType.msgLine,
                    color         = KoalaDark,
                    fontFamily    = Nunito,
                    modifier      = Modifier.padding(bottom = 6.dp),
                )
                Box {
                    Row(
                        modifier = Modifier
                            .alpha(actionAlpha)
                            .padding(start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        var copied by remember { mutableStateOf(false) }
                        LaunchedEffect(copied) { if (copied) { delay(1500L); copied = false } }
                        ActionIconButton(
                            icon               = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (copied) "Copied" else "Copy",
                            tint               = HomeGlassIconTint,
                            onClick            = { onCopy(item.text); copied = true },
                        )
                        if (speaker != null) {
                            ActionIconButton(
                                icon               = if (isSpeaking) Icons.AutoMirrored.Outlined.VolumeOff
                                                     else Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = if (isSpeaking) "Stop reading" else "Read aloud",
                                tint               = if (isSpeaking) OrangeBorder else HomeGlassIconTint,
                                onClick            = { onSpeakBubble(item.ttsId, item.text) },
                            )
                        }
                        ActionIconButton(
                            icon               = if (item.rating == Rating.UP) Icons.Filled.ThumbUp
                                                 else Icons.Outlined.ThumbUp,
                            contentDescription = "Thumbs up",
                            tint               = if (item.rating == Rating.UP) OrangeBorder else HomeGlassIconTint,
                            onClick            = { onRate(item.ttsId, toggleRating(item.rating, Rating.UP)) },
                        )
                        ActionIconButton(
                            icon               = if (item.rating == Rating.DOWN) Icons.Filled.ThumbDown
                                                 else Icons.Outlined.ThumbDown,
                            contentDescription = "Thumbs down",
                            tint               = if (item.rating == Rating.DOWN) OrangeBorder else HomeGlassIconTint,
                            onClick            = { onRate(item.ttsId, toggleRating(item.rating, Rating.DOWN)) },
                        )
                        if (isLatestAssistant && !inFlight && !cooldownActive) {
                            ActionIconButton(
                                icon               = Icons.Outlined.Refresh,
                                contentDescription = "Regenerate",
                                tint               = HomeGlassIconTint,
                                onClick            = onRegen,
                            )
                        }
                        if (nowMs > 0L && item.createdAtMs > 0L) {
                            Text(
                                text     = replyAgeLabel(item.createdAtMs, nowMs),
                                fontSize = HomeChatType.timeLabel,
                                fontFamily = Nunito,
                                color    = HomeGlassIconTint.copy(alpha = 0.7f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 2.dp),
                            )
                        }
                    }
                    if (shouldReveal) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                ) {},
                        )
                    }
                }
            }
        }
        is ChatItem.Thinking -> {
            var showStillThinking by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(8_000L); showStillThinking = true }
            Column(modifier = Modifier.fillMaxWidth()) {
                if (animEnabled) ThinkingDots()
                else Text("…", fontSize = HomeChatType.msgText, fontFamily = Nunito, color = HomeGlassIconTint)
                Text(
                    text     = "Still thinking, this can take a moment.",
                    fontSize = HomeChatType.stillThink,
                    fontFamily = Nunito,
                    color    = HomeGlassIconTint,
                    modifier = Modifier.alpha(if (showStillThinking) 1f else 0f),
                )
            }
        }
        is ChatItem.ErrorMsg -> {
            val errorText = when (item.kind) {
                is FollowUpErrorKind.Cooldown   -> "Give me a second…"
                is FollowUpErrorKind.DailyLimit -> "You've used today's questions. Come back tomorrow."
                is FollowUpErrorKind.NoNetwork  -> "I can't connect. Check your internet and try again?"
                is FollowUpErrorKind.Slow       -> "Dozzie is taking too long. Try again?"
                is FollowUpErrorKind.Busy       -> "Dozzie's brain is busy right now. Try again?"
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text       = errorText,
                    color      = HomeGlassIconTint,
                    fontSize   = HomeChatType.errorText,
                    fontFamily = Nunito,
                    lineHeight  = HomeChatType.msgLine,
                )
                if (item.retryQuestion != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text       = "Retry",
                        color      = OrangeBorder,
                        fontSize   = 13.sp,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.SemiBold,
                        modifier   = Modifier
                            .padding(start = 6.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication        = null,
                            ) { onRetryFollowUp(item.retryQuestion) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ResultScreen(
    shot:                   Bitmap,
    response:               AskResponse,
    onClose:                () -> Unit,
    onMinimize:             () -> Unit = {},
    speaker:                DozzieSpeaker? = null,
    petId:                  String = "koala",
    chatThread:             List<ChatItem> = emptyList(),
    followUpInFlight:       Boolean = false,
    followUpCooldownActive: Boolean = false,
    onSendFollowUp:         (String) -> Unit = {},
    onRetryFollowUp:        (String) -> Unit = {},
    onStopFollowUp:         () -> Unit = {},
    onRegenFollowUp:        () -> Unit = {},
    onRateFollowUp:         (Int, Rating) -> Unit = { _, _ -> },
    onEditFollowUp:         (String) -> Unit = {},
) {
    val density   = LocalDensity.current
    val context   = LocalContext.current
    val view      = LocalView.current
    val scope     = rememberCoroutineScope()
    val isPreview = LocalInspectionMode.current

    val animScale = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }
    val animEnabled = animScale > 0f

    // ── TTS speaker state ─────────────────────────────────────────────────────
    var speakerUiState    by remember { mutableStateOf<SpeakerUiState>(SpeakerUiState.Idle) }
    val isSpeaking = speakerUiState != SpeakerUiState.Idle
    // Which chat bubble ttsId is currently speaking (null = main result or not speaking)
    var chatSpeakingTtsId by remember { mutableStateOf<Int?>(null) }
    var chatSpeakerHs     by remember { mutableStateOf<HighlightState?>(null) }
    var editingFollowUp   by remember { mutableStateOf<String?>(null) }
    var nowMs             by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000L); nowMs = System.currentTimeMillis() } }
    DisposableEffect(speaker) {
        speaker?.callback = object : DozzieSpeakerCallback {
            override fun onPreparing() {
                if (chatSpeakingTtsId == null) speakerUiState = SpeakerUiState.Preparing
            }
            override fun onStart() {
                if (chatSpeakingTtsId == null) speakerUiState = SpeakerUiState.Speaking(null)
            }
            override fun onRange(segIndex: Int, wordStart: Int, wordEnd: Int) {
                val hs = HighlightState(segIndex, wordStart, wordEnd)
                if (chatSpeakingTtsId != null) chatSpeakerHs = hs
                else speakerUiState = SpeakerUiState.Speaking(hs)
            }
            override fun onDone() {
                chatSpeakingTtsId = null
                chatSpeakerHs     = null
                speakerUiState    = SpeakerUiState.Idle
            }
            override fun onError(msg: String) {
                chatSpeakingTtsId = null
                chatSpeakerHs     = null
                speakerUiState    = SpeakerUiState.Idle
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        }
        onDispose {
            speaker?.stop()
            speaker?.callback = null
        }
    }

    // ── Dismiss ───────────────────────────────────────────────────────────────
    var closing by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val closeOffsetY by animateFloatAsState(
        targetValue      = if (closing) with(density) { 400.dp.toPx() } else 0f,
        animationSpec    = tween(200),
        finishedListener = { if (closing) onMinimize() },
        label            = "closeY",
    )
    fun dismiss() {
        if (closing) return
        speaker?.stop()
        speakerUiState = SpeakerUiState.Idle
        closing = true
    }

    // ── Sheet entrance ────────────────────────────────────────────────────────
    var sheetEntering by remember { mutableStateOf(animEnabled) }
    val entranceProgress by animateFloatAsState(
        targetValue   = if (sheetEntering) 0f else 1f,
        animationSpec = tween(350, easing = EaseOutQuart),
        label         = "entrance",
    )
    LaunchedEffect(Unit) { sheetEntering = false }

    // ── dstRect for background screenshot ────────────────────────────────────
    var dstRect by remember { mutableStateOf(DstRect(0f, 0f, 0f, 0f)) }
    val shotBmp = remember(shot) { shot.asImageBitmap() }

    // ── Text ──────────────────────────────────────────────────────────────────
    val englishText = response.english?.takeIf { it.isNotBlank() } ?: response.reply
    val (titleText, bodyText) = remember(response.headline, englishText) {
        extractTitleBody(response.headline, englishText)
    }
    val shareText = buildString {
        append(englishText)
        if (!response.meaning.isNullOrBlank()) append("\n\nWhat it means: ${response.meaning}")
    }
    // ── Icon row state ────────────────────────────────────────────────────────
    var thumbsUpActive   by remember { mutableStateOf(false) }
    var thumbsDownActive by remember { mutableStateOf(false) }
    var showMoreMenu     by remember { mutableStateOf(false) }
    var showOriginal     by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val hasOriginal = !response.original.isNullOrBlank()

    // Stop speech when switching original/translation
    androidx.compose.runtime.LaunchedEffect(showOriginal) {
        if (isSpeaking) { speaker?.stop(); speakerUiState = SpeakerUiState.Idle }
    }

    // ── TTS segment list (matches exact displayed text) ───────────────────────
    val strippedMeaning = remember(response.meaning) {
        response.meaning?.let { stripQuotes(it) }?.takeIf { it.isNotBlank() }
    }
    val ttsSegments = remember(titleText, bodyText, strippedMeaning, showOriginal, response.original) {
        buildTtsSegments(titleText, bodyText, strippedMeaning, showOriginal, response.original)
    }

    // Speaker ring animation (always ticking so it's smooth when isSpeaking becomes true)
    val speakerRingTransition = rememberInfiniteTransition(label = "speakerRing")
    val speakerRingScale by speakerRingTransition.animateFloat(
        initialValue  = 1.0f,
        targetValue   = 1.3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "speakerRingScale",
    )
    val speakerRingAlpha by speakerRingTransition.animateFloat(
        initialValue  = 0.4f,
        targetValue   = 0.0f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "speakerRingAlpha",
    )

    // ── Swipe-to-dismiss via NestedScrollConnection ───────────────────────────
    val sheetDragState   = remember { mutableStateOf(0f) }
    val dismissThreshPx  = with(density) { 80.dp.toPx() }
    val scrollState      = rememberScrollState()
    val nestedScrollConn = remember(dismissThreshPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: NestedScrollSource): androidx.compose.ui.geometry.Offset {
                return if (source == NestedScrollSource.UserInput && available.y > 0) {
                    sheetDragState.value = (sheetDragState.value + available.y).coerceAtLeast(0f)
                    androidx.compose.ui.geometry.Offset(0f, available.y)
                } else if (source == NestedScrollSource.UserInput && available.y < 0 && sheetDragState.value > 0) {
                    val consume = (-available.y).coerceAtMost(sheetDragState.value)
                    sheetDragState.value -= consume
                    androidx.compose.ui.geometry.Offset(0f, -consume)
                } else androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                return if (sheetDragState.value >= dismissThreshPx) {
                    dismiss(); available
                } else if (sheetDragState.value > 0) {
                    sheetDragState.value = 0f; Velocity.Zero
                } else Velocity.Zero
            }
        }
    }
    val sheetTranslationY = when {
        closing -> closeOffsetY + sheetDragState.value.coerceAtLeast(0f)
        else    -> (1f - entranceProgress) * with(density) { 400.dp.toPx() } + sheetDragState.value.coerceAtLeast(0f)
    }

    // ── Root ──────────────────────────────────────────────────────────────────
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        // Background screenshot + 50% dim
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    val origin = IntArray(2)
                    view.getLocationOnScreen(origin)
                    val wm = context.getSystemService(WindowManager::class.java)
                    val displayBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        wm.maximumWindowMetrics.bounds
                    } else {
                        val dm = android.util.DisplayMetrics()
                        @Suppress("DEPRECATION")
                        wm.defaultDisplay.getRealMetrics(dm)
                        android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
                    }
                    dstRect = computeDstRect(
                        viewWidth     = it.size.width,
                        viewHeight    = it.size.height,
                        bitmapWidth   = shot.width,
                        bitmapHeight  = shot.height,
                        windowOriginX = origin[0],
                        windowOriginY = origin[1],
                        displayWidth  = displayBounds.width(),
                        displayHeight = displayBounds.height(),
                    )
                },
        ) {
            if (dstRect.width > 0f) {
                drawImage(shotBmp,
                    dstOffset = IntOffset(dstRect.left.roundToInt(), dstRect.top.roundToInt()),
                    dstSize   = IntSize(dstRect.width.roundToInt(), dstRect.height.roundToInt()),
                )
                drawRect(Color.Black.copy(alpha = 0.50f))
            }
        }

        // Outside-tap: hide keyboard only, never close the sheet.
        Box(modifier = Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication        = null,
        ) { keyboardController?.hide() })

        // Minimize button: top-right, below statusBar + 28dp
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 28.dp, end = 20.dp)
                .graphicsLayer { alpha = entranceProgress },
        ) {
            MinimizeButton(onClick = ::dismiss)
        }

        // Sheet + input pill (safe-area aware)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val maxSheetH = maxHeight * 0.70f

            // Input pill
            FollowUpInputPill(
                modifier       = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 28.dp)
                    .graphicsLayer { alpha = entranceProgress },
                inFlight       = followUpInFlight,
                cooldownActive = followUpCooldownActive,
                editingText    = editingFollowUp,
                onSend         = { q ->
                    if (editingFollowUp != null) {
                        onEditFollowUp(q)
                        editingFollowUp = null
                    } else {
                        onSendFollowUp(q)
                    }
                },
                onStop         = onStopFollowUp,
                onCancelEdit   = { editingFollowUp = null },
            )

            // Sheet
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 28.dp + 60.dp + 12.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetH)
                    .graphicsLayer { translationY = sheetTranslationY }
                    .nestedScroll(nestedScrollConn)
                    .shadow(elevation = 28.dp, spotColor = Color.Black.copy(alpha = 0.30f), shape = RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalDensity provides androidx.compose.ui.unit.Density(
                        density   = density.density,
                        fontScale = density.fontScale.coerceAtMost(1.15f),
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Grabber
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .background(GrabberColor, RoundedCornerShape(2.dp)),
                            )
                        }

                        // Scrollable text
                        // BringIntoViewRequesters — one per TTS segment for auto-scroll
                        val bivrs = remember(ttsSegments.size) { List(ttsSegments.size) { BringIntoViewRequester() } }
                        val activeHs = (speakerUiState as? SpeakerUiState.Speaking)?.hs
                        LaunchedEffect(activeHs?.segIndex) {
                            val idx = activeHs?.segIndex ?: return@LaunchedEffect
                            bivrs.getOrNull(idx)?.bringIntoView()
                        }
                        // Auto-scroll to bottom when chat thread grows
                        LaunchedEffect(chatThread.size) {
                            if (chatThread.isNotEmpty()) scrollState.animateScrollTo(scrollState.maxValue)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(scrollState)
                                .padding(start = 22.dp, end = 22.dp, bottom = 8.dp),
                        ) {
                            SelectionContainer {
                                Column {
                                    if (showOriginal && hasOriginal) {
                                        // Seg 0 = original text
                                        Text(
                                            text       = buildHighlightedSegment(response.original!!, 0, activeHs),
                                            color      = SheetText,
                                            fontSize   = 16.sp,
                                            lineHeight  = 26.sp,
                                            modifier   = Modifier.bringIntoViewRequester(bivrs[0]),
                                        )
                                    } else {
                                        var segOffset = 0
                                        if (titleText != null) {
                                            // Seg 0 = title
                                            Text(
                                                text       = buildHighlightedSegment(titleText, segOffset, activeHs),
                                                color      = SheetText,
                                                fontSize   = 18.sp,
                                                lineHeight  = 28.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = Nunito,
                                                modifier   = Modifier.bringIntoViewRequester(bivrs.getOrElse(segOffset) { BringIntoViewRequester() }),
                                            )
                                            segOffset++
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        // Seg segOffset = body
                                        Text(
                                            text       = buildHighlightedSegment(bodyText, segOffset, activeHs),
                                            color      = SheetText,
                                            fontSize   = 16.sp,
                                            lineHeight  = 26.sp,
                                            fontFamily = Nunito,
                                            modifier   = Modifier.bringIntoViewRequester(bivrs.getOrElse(segOffset) { BringIntoViewRequester() }),
                                        )
                                        segOffset++
                                        if (!strippedMeaning.isNullOrBlank()) {
                                            Spacer(Modifier.height(12.dp))
                                            val meaningFull = "What it means: $strippedMeaning"
                                            Text(
                                                text       = buildHighlightedMeaning(meaningFull, segOffset, activeHs),
                                                color      = SheetText,
                                                fontSize   = 15.sp,
                                                lineHeight  = 26.sp,
                                                fontFamily = Nunito,
                                                modifier   = Modifier.bringIntoViewRequester(bivrs.getOrElse(segOffset) { BringIntoViewRequester() }),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text       = "Dozzie is AI and can make mistakes.",
                                        color      = SheetCaption,
                                        fontSize   = 13.sp,
                                        fontFamily = Nunito,
                                    )
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                            // ── Chat thread ───────────────────────────────
                            if (chatThread.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(Color(0xFFEEEAE5)),
                                )
                                Spacer(Modifier.height(8.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp),
                                ) {
                                    val lastAssistantIdx = chatThread.indexOfLast { it is ChatItem.AssistantMsg }
                                    val lastUserIdx      = chatThread.indexOfLast { it is ChatItem.UserMsg }
                                    var sheetRevealFinishedIds by remember {
                                        mutableStateOf<Set<Int>>(
                                            chatThread.filterIsInstance<ChatItem.AssistantMsg>()
                                                .map { it.ttsId }.toSet()
                                        )
                                    }
                                    LaunchedEffect(followUpInFlight) {
                                        if (followUpInFlight) {
                                            sheetRevealFinishedIds = sheetRevealFinishedIds +
                                                chatThread.filterIsInstance<ChatItem.AssistantMsg>().map { it.ttsId }.toSet()
                                        }
                                    }
                                    for ((idx, item) in chatThread.withIndex()) {
                                        ChatBubble(
                                            item              = item,
                                            petId             = petId,
                                            chatSpeakingTtsId = chatSpeakingTtsId,
                                            chatSpeakerHs     = chatSpeakerHs,
                                            animEnabled       = animEnabled,
                                            speaker           = speaker,
                                            onRetryFollowUp   = onRetryFollowUp,
                                            onSpeakBubble     = { ttsId, text ->
                                                val locale = localeForShown(false, text, null)
                                                if (chatSpeakingTtsId == ttsId) {
                                                    speaker?.stop()
                                                    chatSpeakingTtsId = null
                                                    chatSpeakerHs     = null
                                                } else {
                                                    chatSpeakingTtsId = ttsId
                                                    chatSpeakerHs     = null
                                                    speakerUiState    = SpeakerUiState.Idle
                                                    speaker?.speak(
                                                        gen      = ttsId,
                                                        segments = listOf(TtsSegment(text)),
                                                        locale   = locale,
                                                        tapMs    = System.currentTimeMillis(),
                                                    )
                                                }
                                            },
                                            isLatestAssistant = idx == lastAssistantIdx,
                                            isLatestUser      = idx == lastUserIdx,
                                            inFlight          = followUpInFlight,
                                            cooldownActive    = followUpCooldownActive,
                                            onCopy            = { text -> clipboard.setText(AnnotatedString(text)) },
                                            onRegen           = onRegenFollowUp,
                                            onRate            = onRateFollowUp,
                                            onEdit            = {
                                                if (item is ChatItem.UserMsg) editingFollowUp = item.text
                                            },
                                            nowMs             = nowMs,
                                            revealFinished    = if (item is ChatItem.AssistantMsg) item.ttsId in sheetRevealFinishedIds else false,
                                            onRevealFinished  = { if (item is ChatItem.AssistantMsg) sheetRevealFinishedIds = sheetRevealFinishedIds + item.ttsId },
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        // Divider
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEEAE5)))

                        // Icon row
                        Row(
                            modifier              = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                        ) {
                            // Thumbs up
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (thumbsUpActive) OrangeBorder.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        thumbsUpActive = !thumbsUpActive
                                        if (thumbsUpActive) {
                                            thumbsDownActive = false
                                            android.util.Log.d("Dozzie", "result_feedback: up")
                                            Toast.makeText(context, "Thanks for the feedback", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector        = if (thumbsUpActive) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = "Helpful",
                                    tint               = if (thumbsUpActive) OrangeBorder else IconStroke,
                                    modifier           = Modifier.size(22.dp),
                                )
                            }
                            // Thumbs down
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (thumbsDownActive) OrangeBorder.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        thumbsDownActive = !thumbsDownActive
                                        if (thumbsDownActive) {
                                            thumbsUpActive = false
                                            android.util.Log.d("Dozzie", "result_feedback: down")
                                            Toast.makeText(context, "Thanks for the feedback", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector        = if (thumbsDownActive) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                    contentDescription = "Not helpful",
                                    tint               = if (thumbsDownActive) OrangeBorder else IconStroke,
                                    modifier           = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            // Copy
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        clipboard.setText(AnnotatedString(shareText))
                                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = IconStroke, modifier = Modifier.size(22.dp))
                            }
                            // More
                            if (hasOriginal) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                            showMoreMenu = true
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "More", tint = IconStroke, modifier = Modifier.size(22.dp))
                                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                        DropdownMenuItem(
                                            text    = { Text(if (showOriginal) "Show translation" else "Show original", fontFamily = Nunito) },
                                            onClick = { showOriginal = !showOriginal; showMoreMenu = false },
                                        )
                                        DropdownMenuItem(
                                            text    = { Text("Copy original text", fontFamily = Nunito) },
                                            onClick = {
                                                clipboard.setText(AnnotatedString(response.original!!))
                                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                                showMoreMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                            // Speaker / TTS
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        if (isSpeaking) {
                                            speaker?.stop()
                                        } else if (speaker == null) {
                                            Toast.makeText(context, "No text-to-speech engine on this phone.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val shownText = if (showOriginal && hasOriginal) response.original!! else englishText
                                            val locale = localeForShown(showOriginal && hasOriginal, shownText, response.language)
                                            speaker.speak(
                                                gen      = System.identityHashCode(response),
                                                segments = ttsSegments,
                                                locale   = locale,
                                                tapMs    = System.currentTimeMillis(),
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                // Pulsing ring (persimmon, only visible while active)
                                if (isSpeaking && animEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .graphicsLayer {
                                                scaleX = speakerRingScale
                                                scaleY = speakerRingScale
                                                alpha  = speakerRingAlpha
                                            }
                                            .background(IconStroke, CircleShape),
                                    )
                                }
                                Icon(
                                    imageVector        = if (isSpeaking) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop" else "Read aloud",
                                    tint               = IconStroke,
                                    modifier           = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
    // Back key: overlay window lacks FLAG_NOT_FOCUSABLE so key events arrive, but
    // BackHandler needs an OnBackPressedDispatcherOwner which Service does not provide.
}

// ── TTS speaker UI state ──────────────────────────────────────────────────────

sealed class SpeakerUiState {
    object Idle      : SpeakerUiState()
    object Preparing : SpeakerUiState()
    data class Speaking(val hs: HighlightState?) : SpeakerUiState()
}

// ── TTS highlight helpers ─────────────────────────────────────────────────────

/**
 * Build an AnnotatedString with highlight colors for a plain-text segment.
 * [hs] null = no highlight (normal color throughout).
 */
internal fun buildHighlightedSegment(text: String, segIdx: Int, hs: HighlightState?): AnnotatedString {
    if (hs == null) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        when {
            segIdx < hs.segIndex -> addStyle(SpanStyle(color = SheetText), 0, text.length)
            segIdx > hs.segIndex -> addStyle(SpanStyle(color = Gray9A),    0, text.length)
            else -> {
                val ws = hs.wordStart.coerceIn(0, text.length)
                val we = hs.wordEnd.coerceIn(ws, text.length)
                if (ws > 0) addStyle(SpanStyle(color = SheetText), 0, ws)
                addStyle(SpanStyle(color = IconStroke, fontWeight = FontWeight.SemiBold), ws, we)
                if (we < text.length) addStyle(SpanStyle(color = Gray9A), we, text.length)
            }
        }
    }
}

/**
 * Build an AnnotatedString for the meaning segment ("What it means: …").
 * Preserves bold on the label; overlays highlight colors.
 * [fullText] = "What it means: stripped meaning"
 */
internal fun buildHighlightedMeaning(fullText: String, segIdx: Int, hs: HighlightState?): AnnotatedString {
    val labelLen = "What it means: ".length.coerceAtMost(fullText.length)
    return buildAnnotatedString {
        append(fullText)
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, labelLen)
        if (hs == null) return@buildAnnotatedString
        when {
            segIdx < hs.segIndex -> addStyle(SpanStyle(color = SheetText), 0, fullText.length)
            segIdx > hs.segIndex -> addStyle(SpanStyle(color = Gray9A),    0, fullText.length)
            else -> {
                val ws = hs.wordStart.coerceIn(0, fullText.length)
                val we = hs.wordEnd.coerceIn(ws, fullText.length)
                if (ws > 0) addStyle(SpanStyle(color = SheetText), 0, ws)
                addStyle(SpanStyle(color = IconStroke, fontWeight = FontWeight.SemiBold), ws, we)
                if (we < fullText.length) addStyle(SpanStyle(color = Gray9A), we, fullText.length)
            }
        }
    }
}

// ── Compose Previews ─────────────────────────────────────────────────────────

private fun makePreviewBitmap(w: Int, h: Int, color: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(color)
    return bmp
}

private fun fakeResponse(english: String, meaning: String? = null, headline: String? = null, original: String? = null) = AskResponse(
    original = original,
    english  = english,
    meaning  = meaning,
    headline = headline,
    reply    = english,
    language = "Tamil",
)

@Preview(name = "Result 360dp scale1.0 short", widthDp = 360, heightDp = 800, fontScale = 1.0f)
@Composable
private fun PreviewResultShort360() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse("Hello from Tamil Nadu.", "A common greeting."),
        onClose  = {},
    )
}

@Preview(name = "Result 411dp scale1.5 long", widthDp = 411, heightDp = 891, fontScale = 1.5f)
@Composable
private fun PreviewResultLong411() {
    val shot = remember { makePreviewBitmap(411, 891, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse(
            english  = "Long body paragraph that goes on for several lines to test scrolling behaviour on a small screen with large font scale. It keeps going to make sure the sheet scrolls correctly and the icon row stays pinned at the bottom.",
            meaning  = "This phrase is commonly used in Tamil Nadu to express a formal welcome or acknowledge someone's presence in a gathering.",
            headline = "A Formal Welcome",
        ),
        onClose  = {},
    )
}

@Preview(name = "Result 360dp scale1.5 short", widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
private fun PreviewResultShort360Large() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse("Short text.", null),
        onClose  = {},
    )
}

@Preview(name = "Result 411dp scale1.0 headline", widthDp = 411, heightDp = 891, fontScale = 1.0f)
@Composable
private fun PreviewResultHeadline411() {
    val shot = remember { makePreviewBitmap(411, 891, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse(
            english  = "Welcome to Tamil Nadu!\nThis beautiful state in southern India is known for its rich culture and temple architecture.",
            headline = "Welcome to Tamil Nadu!",
        ),
        onClose  = {},
    )
}

// ── 5-icon row previews (original != null → More button visible) ──────────────

@Preview(name = "5-icons 360dp scale1.0", widthDp = 360, heightDp = 800, fontScale = 1.0f)
@Composable
private fun PreviewResult5Icons360() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse(
            english  = "How are you?",
            meaning  = "A common greeting in Tamil.",
            original = "நீங்கள் எப்படி இருக்கிறீர்கள்?",
        ),
        onClose  = {},
    )
}

@Preview(name = "5-icons 411dp scale1.5", widthDp = 411, heightDp = 891, fontScale = 1.5f)
@Composable
private fun PreviewResult5Icons411Large() {
    val shot = remember { makePreviewBitmap(411, 891, android.graphics.Color.DKGRAY) }
    ResultScreen(
        shot     = shot,
        response = fakeResponse(
            english  = "Have you eaten rice?",
            meaning  = "A traditional Tamil greeting that expresses care and hospitality.",
            original = "சாப்பிட்டீர்களா?",
        ),
        onClose  = {},
    )
}

// Keep these for the error screen (they are still used by AskErrorScreen below).
@Composable
private fun SectionLabel(text: String) {
    Text(
        text       = text.uppercase(),
        fontSize   = 10.sp,
        fontFamily = Nunito,
        color      = Color(0xFFB0A8A0),
        modifier   = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun SectionBody(text: String) {
    Text(
        text       = text,
        fontSize   = 16.sp,
        fontFamily = Nunito,
        color      = Color(0xFF2C2420),
    )
}

// ── AskErrorScreen ────────────────────────────────────────────────────────────

@Composable
internal fun AskErrorScreen(
    shot:       Bitmap,
    kind:       AskFailureKind,
    onRetry:    () -> Unit,
    onRedraw:   () -> Unit,
    onClose:    () -> Unit,
    onMinimize: () -> Unit = {},
) {
    val context   = LocalContext.current
    val view      = LocalView.current
    val density   = LocalDensity.current

    val shortMessage = when (kind) {
        AskFailureKind.RateLimited   -> "Dozzie needs a moment — try again soon."
        AskFailureKind.NoNetwork     -> "No connection — check Wi-Fi or data."
        AskFailureKind.ServerWaking  -> "Server is waking up — try again."
        AskFailureKind.UpstreamError -> "Couldn't read that. Try again?"
    }

    var dstRect by remember { mutableStateOf(DstRect(0f, 0f, 0f, 0f)) }
    val shotBmp = remember(shot) { shot.asImageBitmap() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        // Background: screenshot + 50% dim (same canvas approach as ResultScreen to avoid shift)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val origin = IntArray(2)
                    view.getLocationOnScreen(origin)
                    val wm = context.getSystemService(WindowManager::class.java)
                    val displayBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        wm.maximumWindowMetrics.bounds
                    } else {
                        val dm = android.util.DisplayMetrics()
                        @Suppress("DEPRECATION")
                        wm.defaultDisplay.getRealMetrics(dm)
                        android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
                    }
                    dstRect = computeDstRect(
                        viewWidth     = coords.size.width,
                        viewHeight    = coords.size.height,
                        bitmapWidth   = shot.width,
                        bitmapHeight  = shot.height,
                        windowOriginX = origin[0],
                        windowOriginY = origin[1],
                        displayWidth  = displayBounds.width(),
                        displayHeight = displayBounds.height(),
                    )
                },
        ) {
            with(shotBmp) {
                drawImage(
                    this,
                    dstOffset = IntOffset(dstRect.left.roundToInt(), dstRect.top.roundToInt()),
                    dstSize   = IntSize(
                        (dstRect.right  - dstRect.left).roundToInt(),
                        (dstRect.bottom - dstRect.top).roundToInt(),
                    ),
                )
            }
            drawRect(color = Color.Black.copy(alpha = 0.50f), size = this.size)
        }

        // Minimize top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 28.dp, end = 20.dp),
        ) {
            MinimizeButton(onClick = onMinimize)
        }

        // Bottom pill + actions
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 28.dp, start = 12.dp, end = 12.dp),
        ) {
            // Redraw + Close row (right-aligned, above pill)
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .shadow(6.dp, RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.20f))
                        .background(Color.White, RoundedCornerShape(50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onRedraw,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text       = "Redraw",
                        color      = SheetText,
                        fontSize   = 14.sp,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onClose,
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text       = "Close",
                        color      = Color.White,
                        fontSize   = 14.sp,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // 60dp white pill: message left + persimmon retry circle right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(elevation = 12.dp, shape = RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.30f))
                    .background(Color.White, RoundedCornerShape(50)),
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalDensity provides androidx.compose.ui.unit.Density(
                        density   = density.density,
                        fontScale = density.fontScale.coerceAtMost(1.15f),
                    )
                ) {
                    Text(
                        text       = shortMessage,
                        color      = SheetText,
                        fontSize   = 17.sp,
                        fontFamily = Nunito,
                        maxLines   = 1,
                        overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier   = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 22.dp, end = 68.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onRetry,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier         = Modifier.size(44.dp).background(IconStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector        = Icons.Outlined.Refresh,
                            contentDescription = "Retry",
                            tint               = Color.White,
                            modifier           = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

// ── Error screen previews ─────────────────────────────────────────────────────

@Preview(name = "Error 360dp scale1.0", widthDp = 360, heightDp = 800, fontScale = 1.0f)
@Composable
private fun PreviewError360() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    AskErrorScreen(shot = shot, kind = AskFailureKind.UpstreamError, onRetry = {}, onRedraw = {}, onClose = {})
}

@Preview(name = "Error 411dp scale1.5", widthDp = 411, heightDp = 891, fontScale = 1.5f)
@Composable
private fun PreviewError411Large() {
    val shot = remember { makePreviewBitmap(411, 891, android.graphics.Color.DKGRAY) }
    AskErrorScreen(shot = shot, kind = AskFailureKind.NoNetwork, onRetry = {}, onRedraw = {}, onClose = {})
}

@Preview(name = "Error 360dp scale1.5", widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
private fun PreviewError360Large() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    AskErrorScreen(shot = shot, kind = AskFailureKind.ServerWaking, onRetry = {}, onRedraw = {}, onClose = {})
}
