package com.athif.dozzie

import android.graphics.Bitmap
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
            // Hint at top
            if (!strokeLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text       = "Circle what you want me to read 🐾",
                        color      = Color.White,
                        fontSize   = 15.sp,
                        fontFamily = Nunito,
                    )
                }
            }

            // Cancel button — top-end, 48dp+ touch target
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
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
                    tint               = Color.White,
                    modifier           = Modifier.size(22.dp),
                )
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

// ── AskLoadingScreen ──────────────────────────────────────────────────────────

@Composable
internal fun AskLoadingScreen(onCancel: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "spin")
    val angle by transition.animateFloat(
        initialValue  = 0f,
        targetValue   = 360f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label         = "spin",
    )

    // After 15 s, show a friendly cold-start explanation.
    var showWakeUpMessage by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(15_000L)
        showWakeUpMessage = true
    }

    val bodyText = if (showWakeUpMessage) {
        "Dozzie is waking up the server — this can take up to a minute. Hang tight! 🐾"
    } else {
        "Dozzie is reading…"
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
                text     = "🐾",
                fontSize = 40.sp,
                modifier = Modifier.rotate(angle),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text       = bodyText,
                color      = Color.White,
                fontSize   = 16.sp,
                fontFamily = Nunito,
                textAlign  = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = onCancel,
                    )
                    .padding(horizontal = 28.dp, vertical = 10.dp),
            ) {
                Text(
                    text       = "Cancel",
                    color      = Color.White,
                    fontSize   = 15.sp,
                    fontFamily = Fredoka,
                )
            }
        }
    }
}

// ── ResultCard ────────────────────────────────────────────────────────────────

@Composable
internal fun ResultCard(
    response: AskResponse,
    onClose:  () -> Unit,
) {
    @Suppress("DEPRECATION") val clipboardManager = LocalClipboardManager.current
    val scrollState      = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFFCF8F5))
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState),
            ) {
                if (!response.original.isNullOrBlank()) {
                    SectionLabel("Original")
                    SectionBody(response.original)
                    Spacer(Modifier.height(16.dp))
                }
                if (!response.english.isNullOrBlank()) {
                    SectionLabel("English")
                    SectionBody(response.english)
                    Spacer(Modifier.height(16.dp))
                }
                if (!response.meaning.isNullOrBlank()) {
                    SectionLabel("What it means")
                    SectionBody(response.meaning)
                    Spacer(Modifier.height(16.dp))
                }
                if (response.original.isNullOrBlank() &&
                    response.english.isNullOrBlank() &&
                    response.meaning.isNullOrBlank()
                ) {
                    SectionBody(response.reply)
                    Spacer(Modifier.height(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                if (!response.english.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(KoalaPeach)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication        = null,
                                onClick           = { clipboardManager.setText(AnnotatedString(response.english ?: "")) },
                            )
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text("Copy", color = Color.White, fontSize = 15.sp, fontFamily = Fredoka)
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(Color(0xFFECE8E3))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            onClick           = onClose,
                        )
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text("Close", color = Color(0xFF4A4040), fontSize = 15.sp, fontFamily = Fredoka)
                }
            }
        }
    }
}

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
