package com.athif.dozzie

import android.graphics.Bitmap
import android.os.Build
import android.view.WindowManager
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
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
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
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaPeach
import com.athif.dozzie.ui.theme.Nunito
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
 * Shared overlay used for both [CircleState.Asking] and [CircleState.Result].
 *
 * @param shot     Full-screen frozen bitmap.
 * @param rect     Bitmap-pixel rect of the circled region.
 * @param response Non-null in Phase 2 (Result); null in Phase 1 (Asking).
 * @param onCancel Called when the user taps Cancel (Phase 1 only) or Back.
 * @param onClose  Called when the user taps Close (Phase 2) or Back.
 */
@Composable
internal fun TranslateOverlay(
    shot:     Bitmap,
    rect:     PixelRect,
    response: AskResponse?,
    petId:    String = "koala",
    onCancel: () -> Unit,
    onClose:  () -> Unit,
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

    // ── Blurred strip for glass bar background ────────────────────────────────
    // Crop bottom 30% of shot → downscale 1/8 → upscale (cheap box-blur proxy).
    // Runs once per shot after dstRect is known; fallback to null → solid white.
    var barBlurBitmap by remember(shot) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(shot, dstRect) {
        if (dstRect.width <= 0f || barBlurBitmap != null) return@LaunchedEffect
        barBlurBitmap = withContext(Dispatchers.Default) {
            try {
                val cropTop = (shot.height * 0.70f).toInt().coerceAtMost(shot.height - 2)
                val cropH   = (shot.height - cropTop).coerceAtLeast(1)
                val strip   = android.graphics.Bitmap.createBitmap(shot, 0, cropTop, shot.width, cropH)
                val sw = strip.width; val sh = strip.height
                val small   = android.graphics.Bitmap.createScaledBitmap(strip, (sw / 8).coerceAtLeast(1), (sh / 8).coerceAtLeast(1), true)
                strip.recycle()
                val blurred = android.graphics.Bitmap.createScaledBitmap(small, sw, sh, true)
                small.recycle()
                blurred.asImageBitmap()
            } catch (_: Exception) { null }
        }
    }

    // ── Status text state ─────────────────────────────────────────────────────
    val isAsking = response == null
    // Stage 0 = 0–8 s, Stage 1 = 8–15 s, Stage 2 = 15 s+
    var readingStage by remember { mutableStateOf(0) }
    val chipText = when {
        !isAsking -> {
            val lang = response?.language
            if (!lang.isNullOrBlank()) "$lang → English" else "Translated"
        }
        readingStage == 0 -> "Reading the text"
        readingStage == 1 -> "Still reading, long text"
        else              -> "Waking the server"
    }
    val hintText = when (readingStage) {
        0    -> "Usually takes about 10 to 20 seconds"
        1    -> "Hang on, longer text takes a bit more time"
        else -> "The first request can take up to a minute"
    }
    // Cross-fade keys — change when either label changes.
    val chipKey = chipText
    val hintKey = hintText

    androidx.compose.runtime.LaunchedEffect(isAsking) {
        if (isAsking) {
            readingStage = 0
            kotlinx.coroutines.delay(8_000L)
            if (isAsking) readingStage = 1
            kotlinx.coroutines.delay(7_000L)
            if (isAsking) readingStage = 2
        } else {
            readingStage = 0
        }
    }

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
    // Indeterminate progress segment: 0→1 over 1400ms, ease-in-out.
    val progressOffset by pulseTransition.animateFloat(
        initialValue  = -0.35f,
        targetValue   = 1.00f,
        animationSpec = infiniteRepeatable(
            tween(1400, easing = FastOutSlowInEasing),
            RepeatMode.Restart,
        ),
        label         = "progress",
    )
    // Dot phase: 0→1 over 1200ms; each dot lights up at 1/3 and 2/3.
    val dotPhase by pulseTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label         = "dots",
    )
    // Bob animation for the pet icon: 0→1→0 over 1200ms, ease-in-out.
    val bobOffset by pulseTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(tween(600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "bob",
    )

    // ── Scan-line reveal (Phase 2) ────────────────────────────────────────────
    var revealProgress by remember { mutableStateOf(if (animEnabled) 0f else 1f) }
    var buttonsAlpha   by remember { mutableStateOf(if (animEnabled) 0f else 1f) }
    var copied         by remember { mutableStateOf(false) }

    // English / Original switch
    var showOriginal by remember { mutableStateOf(false) }
    val hasOriginal = !response?.original.isNullOrBlank()

    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    val englishText  = response?.let { r -> r.english?.takeIf { it.isNotBlank() } ?: r.reply } ?: ""
    val originalText = response?.original?.takeIf { it.isNotBlank() } ?: ""
    val displayText  = if (showOriginal && hasOriginal) originalText else englishText

    // Cross-fade alpha for the two text layers (200ms).
    val englishAlpha  by androidx.compose.animation.core.animateFloatAsState(
        targetValue   = if (!showOriginal) 1f else 0f,
        animationSpec = tween(200),
        label         = "engAlpha",
    )
    val originalAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue   = if (showOriginal) 1f else 0f,
        animationSpec = tween(200),
        label         = "origAlpha",
    )

    androidx.compose.runtime.LaunchedEffect(response) {
        if (response != null && animEnabled) {
            val start = android.os.SystemClock.elapsedRealtime()
            val duration = 2200L
            while (true) {
                val elapsed = android.os.SystemClock.elapsedRealtime() - start
                revealProgress = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
                if (revealProgress >= 1f) break
                kotlinx.coroutines.delay(16L)
            }
            revealProgress = 1f
            // Fade in buttons after sweep
            val btnStart = android.os.SystemClock.elapsedRealtime()
            val btnDuration = 300L
            while (true) {
                val elapsed = android.os.SystemClock.elapsedRealtime() - btnStart
                buttonsAlpha = (elapsed.toFloat() / btnDuration).coerceIn(0f, 1f)
                if (buttonsAlpha >= 1f) break
                kotlinx.coroutines.delay(16L)
            }
            buttonsAlpha = 1f
        }
    }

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
                // 35% dim over the whole screenshot
                drawRect(Color.Black.copy(alpha = 0.35f))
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

            val borderColor = if (isAsking) OrangeBorder.copy(alpha = pulseAlpha) else OrangeBorder
            val borderScale = if (isAsking && animEnabled) pulseScale else 1f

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

                if (isAsking && animEnabled) {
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

                if (response != null) {
                    val panelH = panelBottom - panelTop
                    val clipH  = panelH * revealProgress

                    // Opaque white panel — clipped top to bottom by revealProgress
                    clipRect(
                        left   = panelLeft,
                        top    = panelTop,
                        right  = panelRight,
                        bottom = panelTop + clipH,
                    ) {
                        drawRoundRect(
                            color        = PanelBg,
                            topLeft      = Offset(panelLeft, panelTop),
                            size         = Size(panelRight - panelLeft, panelH),
                            cornerRadius = CornerRadius(cornerPx),
                        )
                        // Orange border on the white panel
                        drawRoundRect(
                            color        = OrangeBorder,
                            topLeft      = Offset(panelLeft, panelTop),
                            size         = Size(panelRight - panelLeft, panelH),
                            cornerRadius = CornerRadius(cornerPx),
                            style        = Stroke(width = borderWidthPx),
                        )
                    }

                    // Reveal scan line
                    if (revealProgress < 1f && animEnabled) {
                        val scanY = panelTop + clipH
                        drawLine(
                            color       = OrangeScan,
                            start       = Offset(panelLeft,  scanY),
                            end         = Offset(panelRight, scanY),
                            strokeWidth = scanWidthPx,
                        )
                    }
                }
            }

            // ── Layer 3: panel text — two cross-fading layers (English / Original) ──
            if (response != null && dstRect.width > 0f) {
                val panelWidthDp  = with(density) { (panelRight - panelLeft).toDp() }
                val panelHeightDp = with(density) { (panelBottom - panelTop).toDp() }
                val textPadDp     = 12.dp

                // Pick font size based on text length: 18sp for short, down to 13sp for long.
                val panelFontSp = when {
                    englishText.length <= 80  -> 18f
                    englishText.length <= 160 -> 16f
                    englishText.length <= 300 -> 14f
                    else                      -> 13f
                }

                @Composable
                fun PanelText(text: String, alpha: Float) {
                    val scrollState = rememberScrollState()
                    val scrollMod = if (revealProgress >= 1f) Modifier.verticalScroll(scrollState)
                                    else Modifier
                    Box(
                        modifier = Modifier
                            .padding(textPadDp)
                            .then(scrollMod),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text       = text,
                            color      = PanelText.copy(
                                alpha  = (revealProgress.coerceIn(0f, 1f)) * alpha,
                            ),
                            fontSize   = panelFontSp.sp,
                            fontFamily = Nunito,
                            textAlign  = TextAlign.Center,
                            modifier   = Modifier.graphicsLayer {
                                translationY = (1f - revealProgress.coerceIn(0f, 1f)) * 24f
                            },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .absoluteOffset(
                            x = with(density) { panelLeft.toDp() },
                            y = with(density) { panelTop.toDp() },
                        )
                        .size(width = panelWidthDp, height = panelHeightDp)
                        .clipToBounds(),
                    contentAlignment = Alignment.Center,
                ) {
                    // English layer
                    if (englishAlpha > 0f) PanelText(englishText, englishAlpha)
                    // Original layer (overlapping, cross-fades)
                    if (originalAlpha > 0f && hasOriginal) PanelText(originalText, originalAlpha)
                }
            }
        }

        // ── Layer 4: bottom bar ───────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Result bar: only shown in Phase 2
            if (!isAsking) Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .drawBehind {
                        barBlurBitmap?.let { bmp ->
                            drawImage(bmp,
                                dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                                dstSize   = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                            )
                        }
                        drawRect(if (barBlurBitmap != null) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.94f))
                        drawLine(Color.White.copy(alpha = 0.80f), androidx.compose.ui.geometry.Offset(0f, 1f), androidx.compose.ui.geometry.Offset(size.width, 1f), strokeWidth = 2f)
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Chip row: status chip + optional English/Original switch
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment     = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text       = chipText,
                            color      = GlassDark,
                            fontSize   = 13.sp,
                            fontFamily = Nunito,
                            textAlign  = TextAlign.Center,
                            maxLines   = 1,
                            overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    if (!isAsking && hasOriginal) {
                        Spacer(Modifier.width(8.dp))
                        // Segmented pill switch
                        Row(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(50.dp))
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(false to "English", true to "Original").forEach { (isOrig, label) ->
                                val selected = showOriginal == isOrig
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50.dp))
                                        .background(
                                            if (selected) OrangeBorder else Color.Transparent,
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication        = null,
                                        ) { showOriginal = isOrig; copied = false }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text       = label,
                                        color      = if (selected) GlassDark else GlassSecondary,
                                        fontSize   = 12.sp,
                                        fontFamily = Fredoka,
                                        maxLines   = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                ) {
                    // Copy button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(OrangeBorder.copy(alpha = buttonsAlpha))
                            .then(
                                if (buttonsAlpha > 0f) Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                ) {
                                    if (displayText.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(displayText))
                                        copied = true
                                    }
                                } else Modifier
                            )
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text       = if (copied) "Copied" else "Copy",
                            color      = GlassDark.copy(alpha = buttonsAlpha),
                            fontSize   = 15.sp,
                            fontFamily = Fredoka,
                        )
                    }
                    // Close button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.10f * buttonsAlpha))
                            .then(
                                if (buttonsAlpha > 0f) Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                    onClick           = onClose,
                                ) else Modifier
                            )
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text       = "Close",
                            color      = GlassDark.copy(alpha = buttonsAlpha),
                            fontSize   = 15.sp,
                            fontFamily = Fredoka,
                        )
                    }
                }
            }
            // ── Phase 1: reading bar (completely separate layout) ─────────────
            if (isAsking) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .drawBehind {
                            barBlurBitmap?.let { bmp ->
                                drawImage(bmp,
                                    dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                                    dstSize   = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                                )
                            }
                            drawRect(if (barBlurBitmap != null) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.94f))
                            drawLine(Color.White.copy(alpha = 0.80f), androidx.compose.ui.geometry.Offset(0f, 1f), androidx.compose.ui.geometry.Offset(size.width, 1f), strokeWidth = 2f)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Thin indeterminate progress line along top edge
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.Black.copy(alpha = 0.10f)),
                    ) {
                        if (animEnabled) {
                            // Sliding 35%-wide orange segment
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .fillMaxWidth(0.35f)
                                    .graphicsLayer {
                                        translationX = progressOffset * size.width / 0.35f
                                    }
                                    .background(OrangeBorder),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(OrangeBorder),
                            )
                        }
                    }

                    // Content row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Pet icon — bobs up and down 3dp, no background
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .graphicsLayer {
                                    translationY = if (animEnabled) (bobOffset * 2f - 1f) * with(density) { 3.dp.toPx() } else 0f
                                },
                        ) {
                            when (petId) {
                                "otter"    -> OtterHeadAvatar(Modifier.fillMaxSize())
                                "capybara" -> CapybaraHeadAvatar(Modifier.fillMaxSize())
                                "fox"      -> FoxHeadAvatar(Modifier.fillMaxSize())
                                else       -> KoalaHeadAvatar(Modifier.fillMaxSize())
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        // Two text lines with cross-fade on stage change
                        Column(modifier = Modifier.weight(1f)) {
                            // Line 1: status text + animated dots
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text       = chipText,
                                    color      = GlassDark,
                                    fontSize   = 14.sp,
                                    fontFamily = Nunito,
                                    maxLines   = 1,
                                    overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                // Animated dots
                                Row {
                                    for (i in 0..2) {
                                        val dotAlpha = if (!animEnabled) 1f else {
                                            val threshold = i / 3f
                                            if (dotPhase > threshold) 1f else 0.25f
                                        }
                                        Text(
                                            text     = ".",
                                            color    = GlassDark.copy(alpha = dotAlpha),
                                            fontSize = 14.sp,
                                        )
                                    }
                                }
                            }
                            // Line 2: hint text
                            Text(
                                text       = hintText,
                                color      = GlassSecondary,
                                fontSize   = 12.sp,
                                fontFamily = Nunito,
                                maxLines   = 2,
                                overflow   = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Cancel pill — low emphasis
                    Box(
                        modifier = Modifier
                            .padding(bottom = 12.dp, top = 8.dp)
                            .border(
                                width  = 0.5.dp,
                                color  = Color.Black.copy(alpha = 0.30f),
                                shape  = RoundedCornerShape(20.dp),
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication        = null,
                                onClick           = onCancel,
                            )
                            .padding(horizontal = 28.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text       = "Cancel",
                            color      = GlassDark.copy(alpha = 0.65f),
                            fontSize   = 13.sp,
                            fontFamily = Fredoka,
                        )
                    }
                }
            }
        }
    }
}

// ── ResultScreen ─────────────────────────────────────────────────────────────
//
// New result UI: frozen screenshot bg (50% dim) + crop card at top + white sheet.

private val SheetBg       = Color(0xFFFFFFFF)
private val SheetText     = Color(0xFF1F1A17)
private val SheetCaption  = Color(0xFF6F665E)
private val GrabberColor  = Color(0xFFD6D1CB)
private val IconStroke    = Color(0xFFE8590C)

@Composable
internal fun ResultScreen(
    shot:     Bitmap,
    crop:     Bitmap,
    rect:     PixelRect,
    response: AskResponse,
    petId:    String = "koala",
    onClose:  () -> Unit,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val view    = LocalView.current
    val scope   = rememberCoroutineScope()

    val animScale = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }
    val animEnabled = animScale > 0f

    // dstRect for background screenshot mapping
    var dstRect by remember { mutableStateOf(DstRect(0f, 0f, 0f, 0f)) }
    val shotBmp = remember(shot) { shot.asImageBitmap() }
    val cropBmp = remember(crop) { crop.asImageBitmap() }

    // Compose the share text once
    val englishText = response.english?.takeIf { it.isNotBlank() } ?: response.reply
    val shareText = buildString {
        append(englishText)
        if (!response.meaning.isNullOrBlank()) {
            append("\n\nWhat it means: ")
            append(response.meaning)
        }
    }

    // Parse title vs body: if ≥2 lines and first line < 100 chars, split
    val lines       = englishText.lines().filter { it.isNotBlank() }
    val hasTitle    = lines.size >= 2 && lines[0].length < 100
    val titleText   = if (hasTitle) lines[0] else null
    val bodyText    = if (hasTitle) lines.drop(1).joinToString("\n") else englishText

    // Animation: 0→1 over 350ms
    var animProgress by remember { mutableStateOf(if (animEnabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!animEnabled) return@LaunchedEffect
        val start = android.os.SystemClock.elapsedRealtime()
        while (true) {
            val t = ((android.os.SystemClock.elapsedRealtime() - start) / 350f).coerceIn(0f, 1f)
            // Ease-out quart: 1 - (1-t)^4
            val eased = 1f - (1f - t) * (1f - t) * (1f - t) * (1f - t)
            animProgress = eased
            if (t >= 1f) break
            delay(16L)
        }
    }

    var copied by remember { mutableStateOf(false) }
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClose,
            ),
    ) {
        // ── Background: frozen screenshot + 50% dim ───────────────────────────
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

        // ── Content layer (safe-area aware) ───────────────────────────────────
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                // Absorb taps on content so they don't propagate to dimmed bg close
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null,
                    onClick           = {},
                ),
        ) {
            val screenWDp = maxWidth
            val screenHDp = maxHeight

            // ── Crop card ─────────────────────────────────────────────────────
            val sideMarginDp  = 20.dp
            val cardTopDp     = 24.dp
            val cardWidthDp   = screenWDp - sideMarginDp * 2
            val aspectRatio   = if (crop.width > 0 && crop.height > 0)
                crop.height.toFloat() / crop.width.toFloat() else 1f
            val maxCardHDp    = screenHDp * 0.30f
            val cardHeightDp  = (cardWidthDp * aspectRatio).coerceAtMost(maxCardHDp).coerceAtLeast(60.dp)

            // Animate: scale + fade in from origin rect
            val scaleX = dstRect.width / shot.width
            val scaleY = dstRect.height / shot.height
            val originCx = if (dstRect.width > 0f) dstRect.left + (rect.left + rect.right) / 2f * scaleX else 0f
            val originCy = if (dstRect.width > 0f) dstRect.top  + (rect.top + rect.bottom) / 2f * scaleY else 0f
            val cardTargetCxDp = with(density) { screenWDp / 2 }
            val cardTargetCyDp = with(density) { cardTopDp + cardHeightDp / 2 }

            Box(
                modifier = Modifier
                    .padding(start = sideMarginDp, end = sideMarginDp, top = cardTopDp)
                    .fillMaxWidth()
                    .height(cardHeightDp)
                    .graphicsLayer {
                        val s = 0.88f + 0.12f * animProgress
                        this.alpha        = animProgress
                        this.scaleX       = s
                        this.scaleY       = s
                        this.translationY = (1f - animProgress) * (-30f)
                    }
                    .shadow(8.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.70f), RoundedCornerShape(22.dp))
                    // stop taps on card going to bg close
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap             = cropBmp,
                    contentDescription = null,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize(),
                )
            }

            // Pet face — 72dp, overlapping top-right of card
            Box(
                modifier = Modifier
                    .padding(end = sideMarginDp - 12.dp)
                    .size(72.dp)
                    .align(Alignment.TopEnd)
                    .offset(y = cardTopDp - 8.dp)
                    .graphicsLayer { alpha = animProgress },
            ) {
                when (petId) {
                    "otter"    -> OtterHeadAvatar(Modifier.fillMaxSize())
                    "capybara" -> CapybaraHeadAvatar(Modifier.fillMaxSize())
                    "fox"      -> FoxHeadAvatar(Modifier.fillMaxSize())
                    else       -> KoalaHeadAvatar(Modifier.fillMaxSize())
                }
            }

            // ── Sheet ─────────────────────────────────────────────────────────
            val cardBottomDp  = cardTopDp + cardHeightDp
            val sheetTopDp    = cardBottomDp + 12.dp
            val sheetBottomDp = screenHDp - 24.dp

            Box(
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 24.dp)
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .heightIn(min = 80.dp, max = (sheetBottomDp - sheetTopDp).coerceAtLeast(80.dp))
                    .graphicsLayer {
                        alpha        = animProgress
                        translationY = (1f - animProgress) * 80f
                    }
                    .shadow(elevation = 28.dp, spotColor = Color.Black.copy(alpha = 0.30f), shape = RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    // stop taps on sheet going to bg close
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Grabber
                    Box(
                        modifier = Modifier
                            .padding(top = 9.dp)
                            .size(width = 36.dp, height = 4.dp)
                            .align(Alignment.CenterHorizontally)
                            .background(GrabberColor, RoundedCornerShape(2.dp)),
                    )

                    // Scrollable text area
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(start = 22.dp, end = 22.dp, top = 17.dp, bottom = 8.dp),
                    ) {
                        SelectionContainer {
                            Column {
                                // Title (if split)
                                if (titleText != null) {
                                    Text(
                                        text       = titleText,
                                        color      = SheetText,
                                        fontSize   = 18.sp,
                                        lineHeight  = 28.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = Nunito,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                // Body
                                Text(
                                    text       = bodyText,
                                    color      = SheetText,
                                    fontSize   = 16.sp,
                                    lineHeight  = 26.sp,
                                    fontFamily = Nunito,
                                )
                                // Meaning
                                if (!response.meaning.isNullOrBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                append("What it means: ")
                                            }
                                            append(response.meaning)
                                        },
                                        color      = SheetText,
                                        fontSize   = 15.sp,
                                        lineHeight  = 26.sp,
                                        fontFamily = Nunito,
                                    )
                                }
                                // Caption
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text       = "Dozzie is AI and can make mistakes.",
                                    color      = SheetCaption,
                                    fontSize   = 13.sp,
                                    fontFamily = Nunito,
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }

                    // Icon row — pinned at bottom of sheet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, bottom = 14.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                    ) {
                        // Copy
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (copied) OrangeBorder.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                ) {
                                    clipboard.setText(AnnotatedString(shareText))
                                    copied = true
                                    scope.launch { delay(2000L); copied = false }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector        = Icons.Outlined.ContentCopy,
                                contentDescription = if (copied) "Copied" else "Copy",
                                tint               = IconStroke,
                                modifier           = Modifier.size(22.dp),
                            )
                        }
                        // Share
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication        = null,
                                ) {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, null))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector        = Icons.Outlined.Share,
                                contentDescription = "Share",
                                tint               = IconStroke,
                                modifier           = Modifier.size(22.dp),
                            )
                        }
                    }
                }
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

private fun fakeResponse(english: String, meaning: String? = null) = AskResponse(
    original = null,
    english  = english,
    meaning  = meaning,
    reply    = english,
    language = "Tamil",
)

@Preview(name = "Result 360dp scale1.0 short", widthDp = 360, heightDp = 800, fontScale = 1.0f)
@Composable
private fun PreviewResultShort360() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    val crop = remember { makePreviewBitmap(300, 120, android.graphics.Color.LTGRAY) }
    ResultScreen(
        shot     = shot,
        crop     = crop,
        rect     = PixelRect(30, 200, 330, 320),
        response = fakeResponse("Hello from Tamil Nadu.", "A common greeting."),
        onClose  = {},
    )
}

@Preview(name = "Result 411dp scale1.5 long", widthDp = 411, heightDp = 891, fontScale = 1.5f)
@Composable
private fun PreviewResultLong411() {
    val shot = remember { makePreviewBitmap(411, 891, android.graphics.Color.DKGRAY) }
    val crop = remember { makePreviewBitmap(360, 200, android.graphics.Color.LTGRAY) }
    ResultScreen(
        shot     = shot,
        crop     = crop,
        rect     = PixelRect(25, 150, 385, 350),
        response = fakeResponse(
            english = "This is the first headline line that acts as a title.\nAnd this is a much longer body paragraph that goes on for several lines to test scrolling behaviour on a small screen with large font scale applied. It keeps going to make sure the sheet scrolls correctly and the icon row stays pinned at the bottom of the sheet.",
            meaning = "This phrase is commonly used in Tamil Nadu to express a formal welcome or acknowledge someone's presence in a gathering.",
        ),
        onClose  = {},
    )
}

@Preview(name = "Result 360dp scale1.5 short", widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Composable
private fun PreviewResultShort360Large() {
    val shot = remember { makePreviewBitmap(360, 800, android.graphics.Color.DKGRAY) }
    val crop = remember { makePreviewBitmap(300, 300, android.graphics.Color.LTGRAY) }
    ResultScreen(
        shot     = shot,
        crop     = crop,
        rect     = PixelRect(30, 200, 330, 500),
        response = fakeResponse("Short text.", null),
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
    kind:    AskFailureKind,
    onRetry: () -> Unit,
    onRedraw: () -> Unit,
    onClose: () -> Unit,
) {
    val message = when (kind) {
        AskFailureKind.RateLimited   -> "Dozzie needs a short rest — try again in a minute 🐾"
        AskFailureKind.NoNetwork     -> "No network connection. Check your connection and retry."
        AskFailureKind.UpstreamError -> "Dozzie couldn't read that. Try again or redraw."
    }

    Box(
        modifier         = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp),
        ) {
            Text(
                text       = message,
                color      = Color.White,
                fontSize   = 16.sp,
                fontFamily = Nunito,
            )
            Spacer(Modifier.height(24.dp))
            Row {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(KoalaPeach)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onRetry,
                        )
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text("Retry", color = Color.White, fontSize = 15.sp, fontFamily = Fredoka)
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onRedraw,
                        )
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text("Redraw", color = Color.White, fontSize = 15.sp, fontFamily = Fredoka)
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onClose,
                        )
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text("Close", color = Color.White, fontSize = 15.sp, fontFamily = Fredoka)
                }
            }
        }
    }
}
