package com.athif.dozzie

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlin.random.Random

// Runs block(); if the Animatable was preempted but this coroutine is still alive, swallows
// the exception and returns. If this coroutine itself was cancelled, rethrows.
private suspend fun safeAnim(block: suspend () -> Unit) {
    try { block() } catch (e: CancellationException) {
        if (!currentCoroutineContext().isActive) throw e
    }
}

private val FBody      = Color(0xFFE8873A)
private val FBelly     = Color(0xFFFFF1DC)
private val FDark      = Color(0xFF3E2415)
private val FFootDark  = Color(0xFF5A3320)
private val FFootMid   = Color(0xFF8A5A3C)
private val FEarInner  = Color(0xFF6B3F26)
private val FPeach     = Color(0xFFFFAE9E)
private val FCream     = Color(0xFFFDFBF7)

private val F_VIEWBOX       = 512f
private val F_PIVOT_BODY    = Offset(256f, 452f)
private val F_PIVOT_MOUTH   = Offset(256f, 286f)
private val F_PIVOT_CHEEK_L = Offset(168f, 256f)
private val F_PIVOT_CHEEK_R = Offset(344f, 256f)
private val F_PIVOT_LID_L   = Offset(194f, 191f)
private val F_PIVOT_LID_R   = Offset(318f, 191f)
private val F_PIVOT_TAIL    = Offset(350f, 400f)
private val F_PIVOT_SAD_HEAD = Offset(256f, 310f)
private val F_PIVOT_BROW_L   = Offset(194f, 188f)
private val F_PIVOT_BROW_R   = Offset(318f, 188f)
private val F_PIVOT_EYE_L    = Offset(194f, 210f)
private val F_PIVOT_EYE_R    = Offset(318f, 210f)
private val F_PIVOT_EAR_L    = Offset(176f, 160f)
private val F_PIVOT_EAR_R    = Offset(336f, 160f)

class FoxPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()
    val torso       = p("M 150 330 C 140 260 372 260 362 330 C 388 345 410 385 396 420 C 384 455 330 455 256 455 C 182 455 128 455 116 420 C 102 385 124 345 150 330 Z")
    val belly       = p("M 206 290 Q 256 275 306 290 C 326 340 318 398 256 408 C 194 398 186 340 206 290 Z")
    val tail        = p("M 352 404 C 430 424 494 376 482 292 C 476 262 454 246 440 252 C 446 302 420 346 350 362 Z")
    val tailTip     = p("M 482 292 C 476 262 454 246 440 252 C 442 266 444 280 441 294 C 456 298 470 298 482 292 Z")
    val head        = p("M 256 118 C 342 118 394 168 394 218 C 394 262 344 322 256 332 C 168 322 118 262 118 218 C 118 168 170 118 256 118 Z")
    val muzzle      = p("M 122 240 C 156 226 206 242 256 266 C 306 242 356 226 390 240 C 374 292 316 330 256 332 C 196 330 138 292 122 240 Z")
    val earLOuter   = p("M 140 176 L 150 70 L 238 130 Z")
    val earROuter   = p("M 372 176 L 362 70 L 274 130 Z")
    val earLInner   = p("M 162 152 L 160 104 L 206 134 Z")
    val earRInner   = p("M 350 152 L 352 104 L 306 134 Z")
    val nose        = p("M 238 254 C 238 245 274 245 274 254 C 274 265 256 274 256 274 C 256 274 238 265 238 254 Z")
    val browL       = p("M 180 184 Q 194 179 208 184")
    val browR       = p("M 304 184 Q 318 179 332 184")
    val closedL     = p("M 180 208 Q 194 218 208 208")
    val closedR     = p("M 304 208 Q 318 218 332 208")
    val happyL      = p("M 180 214 Q 194 198 208 214")
    val happyR      = p("M 304 214 Q 318 198 332 214")
    val mouthSmile  = p("M 242 288 Q 256 298 270 288")
    val mouthOpen   = p("M 232 286 Q 256 278 280 286 Q 282 328 256 328 Q 230 328 232 286 Z")
    val mouthFrown  = p("M 242 300 Q 256 288 270 300")
}

@Composable
fun FoxCanvas(modifier: Modifier = Modifier, anticipate: Boolean = false, anticipateX: Float = 0f, overMouth: Boolean = false, eatTrigger: Int = 0, onMunchDone: () -> Unit = {}, happyTrigger: Int = 0, onHappyDone: () -> Unit = {}, laughTrigger: Int = 0, onLaughDone: () -> Unit = {}, sadTrigger: Int = 0, onSadDone: () -> Unit = {}, restTrigger: Int = 0, startAsleep: Boolean = false, onWakeUp: () -> Unit = {}, reduceMotion: Boolean = false, blinkOnly: Boolean = false, persistentSad: Boolean = false) {
    val paths = remember { FoxPaths() }
    val d: (Int) -> Int = { if (reduceMotion) maxOf(it / 3, 50) else it }

    val infinite = rememberInfiniteTransition(label = "fox_idle")
    val breatheX by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.015f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "fox_bx",
    )
    val breatheY by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.03f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "fox_by",
    )
    val headBobY by infinite.animateFloat(
        initialValue  = 0f,
        targetValue   = -2f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "fox_bob",
    )
    // Tail wags from -3° to +5° continuously
    val tailAngle by infinite.animateFloat(
        initialValue  = -3f,
        targetValue   = 5f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "fox_tail",
    )

    val lidAnim   = remember { Animatable(0f) }
    val mouthOpen = remember { Animatable(0f) }
    val cheekPuff = remember { Animatable(1f) }
    val sleepNod  = remember { Animatable(0f) }
    val sadAnim   = remember { Animatable(0f) }
    val persistentSadAnim = remember { Animatable(if (persistentSad) 1f else 0f) }

    var isSleeping    by remember { mutableStateOf(false) }
    var isRestMode    by remember { mutableStateOf(false) }
    var isBusy        by remember { mutableStateOf(false) }
    var showHappyEyes by remember { mutableStateOf(false) }
    var isSadLocked   by remember { mutableStateOf(persistentSad) }
    LaunchedEffect(persistentSad) { isSadLocked = persistentSad }
    LaunchedEffect(persistentSad, showHappyEyes) {
        persistentSadAnim.animateTo(if (persistentSad && !showHappyEyes) 1f else 0f, tween(400))
    }

    LaunchedEffect(Unit) {
        supervisorScope {

            // Blink loop
            launch {
                while (true) {
                    delay(2200L + Random.nextLong(3000L))
                    if (isSleeping || isBusy) continue
                    lidAnim.animateTo(1f, tween(80))
                    delay(30)
                    lidAnim.animateTo(0f, tween(80))
                    if (Random.nextFloat() < 0.2f) {
                        delay(180)
                        lidAnim.animateTo(1f, tween(80))
                        delay(30)
                        lidAnim.animateTo(0f, tween(80))
                    }
                }
            }

            // Sleep loop
            launch {
                while (true) {
                    delay(22000L + Random.nextLong(12000L))
                    if (isRestMode || isBusy || blinkOnly || isSadLocked) continue
                    isSleeping = true
                    lidAnim.snapTo(0f)
                    mouthOpen.snapTo(0f)
                    try {
                        safeAnim { mouthOpen.animateTo(0.55f, tween(700)) }
                        delay(300)
                        safeAnim { mouthOpen.animateTo(0f, tween(500)) }
                        safeAnim { lidAnim.animateTo(1f, tween(1800)) }
                        safeAnim { sleepNod.animateTo(14f, tween(1200)) }
                        repeat(4) {
                            safeAnim { cheekPuff.animateTo(1.09f, tween(550)) }
                            safeAnim { cheekPuff.animateTo(1f, tween(700)) }
                        }
                        safeAnim { sleepNod.animateTo(0f, tween(350)) }
                        safeAnim { lidAnim.animateTo(0.5f, tween(100)) }
                        safeAnim { lidAnim.animateTo(1f, tween(80)) }
                        safeAnim { lidAnim.animateTo(0f, tween(220)) }
                    } catch (e: CancellationException) {
                        if (!isActive) throw e
                    } finally {
                        withContext(NonCancellable) {
                            isSleeping = false
                            lidAnim.snapTo(0f)
                            sleepNod.snapTo(0f)
                            cheekPuff.snapTo(1f)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(anticipate) {
        mouthOpen.animateTo(if (anticipate) 0.65f else 0f, tween(300))
    }

    LaunchedEffect(eatTrigger) {
        if (eatTrigger == 0) return@LaunchedEffect
        isBusy = true
        try {
            safeAnim { mouthOpen.animateTo(1f, tween(d(150))) }
            repeat(3) {
                safeAnim { mouthOpen.animateTo(0.25f, tween(d(100))) }
                safeAnim { mouthOpen.animateTo(0.9f,  tween(d(100))) }
            }
            val jc = launch { safeAnim { cheekPuff.animateTo(1.15f, tween(d(180))) } }
            safeAnim { mouthOpen.animateTo(0f, tween(d(200))) }
            safeAnim { jc.join() }
            delay(d(100).toLong())
            safeAnim { cheekPuff.animateTo(1f, tween(d(250))) }
            onMunchDone()
        } finally {
            if (!isActive) isBusy = false
        }
    }

    LaunchedEffect(happyTrigger) {
        if (happyTrigger == 0) return@LaunchedEffect
        try {
            safeAnim { lidAnim.animateTo(0.6f, tween(d(150))) }
            delay(d(80).toLong())
            safeAnim { lidAnim.animateTo(0f, tween(d(100))) }
            showHappyEyes = true
            delay(d(900).toLong())
            showHappyEyes = false
            onHappyDone()
        } finally {
            isBusy = false
        }
    }

    LaunchedEffect(laughTrigger) {
        if (laughTrigger == 0) return@LaunchedEffect
        isBusy = true
        try {
            showHappyEyes = true
            repeat(3) {
                safeAnim { mouthOpen.animateTo(0.65f, tween(d(130))) }
                val puff = launch { safeAnim { cheekPuff.animateTo(1.1f, tween(d(150))) } }
                safeAnim { mouthOpen.animateTo(0f, tween(d(160))) }
                puff.join()
                safeAnim { cheekPuff.animateTo(1f, tween(d(200))) }
            }
            delay(d(300).toLong())
            showHappyEyes = false
            onLaughDone()
        } finally {
            withContext(NonCancellable) {
                isBusy = false
                showHappyEyes = false
                mouthOpen.snapTo(0f)
                cheekPuff.snapTo(1f)
            }
        }
    }

    LaunchedEffect(sadTrigger) {
        if (sadTrigger == 0) { sadAnim.snapTo(0f); return@LaunchedEffect }
        try {
            sadAnim.animateTo(1f, tween(d(400)))
            delay(d(1600).toLong())
            sadAnim.animateTo(0f, tween(d(500)))
            onSadDone()
        } finally {
            withContext(NonCancellable) { sadAnim.animateTo(0f, tween(150)) }
        }
    }

    LaunchedEffect(restTrigger) {
        if (restTrigger == 0) return@LaunchedEffect
        isRestMode = true
        isSleeping = true
        lidAnim.snapTo(0f)
        mouthOpen.snapTo(0f)
        try {
            if (!startAsleep) {
                safeAnim { mouthOpen.animateTo(0.55f, tween(d(700))) }
                delay(d(300).toLong())
                safeAnim { mouthOpen.animateTo(0f, tween(d(500))) }
                safeAnim { lidAnim.animateTo(1f, tween(d(1800))) }
                safeAnim { sleepNod.animateTo(14f, tween(d(1200))) }
            } else {
                lidAnim.snapTo(1f)
                sleepNod.snapTo(14f)
            }
            while (true) {
                safeAnim { cheekPuff.animateTo(1.09f, tween(d(550))) }
                safeAnim { cheekPuff.animateTo(1f, tween(d(700))) }
            }
        } finally {
            withContext(NonCancellable) {
                sleepNod.animateTo(0f, tween(d(350)))
                lidAnim.animateTo(0.5f, tween(d(100)))
                lidAnim.animateTo(1f, tween(d(80)))
                lidAnim.animateTo(0f, tween(d(220)))
                isSleeping = false
                isRestMode = false
                onWakeUp()
            }
        }
    }

    Canvas(modifier = modifier.fillMaxWidth().aspectRatio(1f)) {
        val s = size.minDimension / F_VIEWBOX
        scale(s, pivot = Offset.Zero) {
            // Tail drawn behind body
            withTransform({ rotate(tailAngle, pivot = F_PIVOT_TAIL) }) {
                drawPath(paths.tail,    FBody)
                drawPath(paths.tailTip, FBelly)
            }
            drawFoxBody(paths, breatheX, breatheY)
            drawFoxHeadGroup(
                paths, headBobY, sleepNod.value, lidAnim.value,
                mouthOpen.value, cheekPuff.value, showHappyEyes,
                maxOf(sadAnim.value, persistentSadAnim.value),
            )
            withTransform({ scale(breatheX, breatheY, pivot = F_PIVOT_BODY) }) {
                drawFoxArms()
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun DrawScope.ovalF(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
    drawOval(color, topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))

private val F_CURVE_STROKE      = Stroke(width = 4.5f, cap = StrokeCap.Round)
private val F_EAR_OUTER_STROKE  = Stroke(width = 14f,  cap = StrokeCap.Round)
private val F_EAR_INNER_STROKE  = Stroke(width = 8f,   cap = StrokeCap.Round)

private fun DrawScope.drawFoxArms() {
    drawLine(FBody, Offset(190f, 310f), Offset(226f, 352f), strokeWidth = 38f, cap = StrokeCap.Round)
    drawLine(FBody, Offset(322f, 310f), Offset(286f, 352f), strokeWidth = 38f, cap = StrokeCap.Round)
}

private fun DrawScope.drawFoxBody(p: FoxPaths, breatheX: Float, breatheY: Float) {
    withTransform({ scale(breatheX, breatheY, pivot = F_PIVOT_BODY) }) {
        drawPath(p.torso, FBody)
        drawPath(p.belly, FBelly)
        // Left foot (dark paws with mid-brown toes)
        ovalF(FFootDark, 166f, 424f, 42f, 27f)
        drawCircle(FFootMid, 4.5f, Offset(152f, 420f))
        drawCircle(FFootMid, 4.5f, Offset(168f, 418f))
        drawCircle(FFootMid, 4.5f, Offset(184f, 420f))
        // Right foot
        ovalF(FFootDark, 346f, 424f, 42f, 27f)
        drawCircle(FFootMid, 4.5f, Offset(332f, 420f))
        drawCircle(FFootMid, 4.5f, Offset(348f, 418f))
        drawCircle(FFootMid, 4.5f, Offset(364f, 420f))
        // Neck
        ovalF(FBody, 256f, 305f, 92f, 46f)
    }
}

private fun DrawScope.drawFoxHeadGroup(
    p: FoxPaths,
    headBobY: Float,
    sleepNodY: Float,
    lidScale: Float,
    mouthOpenAmt: Float,
    cheekPuffAmt: Float,
    showHappyEyes: Boolean,
    sadAmt: Float,
) {
    withTransform({ translate(top = headBobY + sleepNodY) }) {
        withTransform({
            translate(0f, 10f * sadAmt)
            rotate(2f * sadAmt, pivot = F_PIVOT_SAD_HEAD)
        }) {
            // Ears with sad droop
            withTransform({ rotate(-14f * sadAmt, pivot = F_PIVOT_EAR_L) }) {
                drawPath(p.earLOuter, FBody,     style = F_EAR_OUTER_STROKE)
                drawPath(p.earLOuter, FBody)
                drawPath(p.earLInner, FEarInner, style = F_EAR_INNER_STROKE)
                drawPath(p.earLInner, FEarInner)
            }
            withTransform({ rotate(14f * sadAmt, pivot = F_PIVOT_EAR_R) }) {
                drawPath(p.earROuter, FBody,     style = F_EAR_OUTER_STROKE)
                drawPath(p.earROuter, FBody)
                drawPath(p.earRInner, FEarInner, style = F_EAR_INNER_STROKE)
                drawPath(p.earRInner, FEarInner)
            }

            // Head + muzzle
            drawPath(p.head,   FBody)
            drawPath(p.muzzle, FBelly)

            // Cheeks
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = F_PIVOT_CHEEK_L) }) {
                ovalF(FPeach.copy(alpha = 0.85f), 168f, 256f, 22f, 14f)
            }
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = F_PIVOT_CHEEK_R) }) {
                ovalF(FPeach.copy(alpha = 0.85f), 344f, 256f, 22f, 14f)
            }

            // Left eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = F_PIVOT_EYE_L)
            }) {
                ovalF(FDark, 194f, 210f, 14f, 16f)
                drawCircle(FCream, 5f, Offset(197f, 206f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = F_PIVOT_LID_L) }) {
                        ovalF(FBody, 194f, 210f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyL, FDark.copy(alpha = fade), style = F_CURVE_STROKE)
                        else              drawPath(p.closedL, FDark.copy(alpha = fade), style = F_CURVE_STROKE)
                    }
                }
            }
            // Right eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = F_PIVOT_EYE_R)
            }) {
                ovalF(FDark, 318f, 210f, 14f, 16f)
                drawCircle(FCream, 5f, Offset(321f, 206f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = F_PIVOT_LID_R) }) {
                        ovalF(FBody, 318f, 210f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyR, FDark.copy(alpha = fade), style = F_CURVE_STROKE)
                        else              drawPath(p.closedR, FDark.copy(alpha = fade), style = F_CURVE_STROKE)
                    }
                }
            }

            // Brows with sad inner-raise
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(-22f * sadAmt, pivot = F_PIVOT_BROW_L)
            }) {
                drawPath(p.browL, FDark, style = F_CURVE_STROKE)
            }
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(22f * sadAmt, pivot = F_PIVOT_BROW_R)
            }) {
                drawPath(p.browR, FDark, style = F_CURVE_STROKE)
            }

            // Nose + highlight
            drawPath(p.nose, FDark)
            ovalF(FCream.copy(alpha = 0.6f), 256f, 251f, 8f, 3.5f)

            // Mouth
            val smileAlpha = ((1f - mouthOpenAmt * 4f) * (1f - sadAmt)).coerceIn(0f, 1f)
            if (smileAlpha > 0f) drawPath(p.mouthSmile, FDark.copy(alpha = smileAlpha), style = F_CURVE_STROKE)
            if (mouthOpenAmt > 0.05f) {
                withTransform({ scale(1f, mouthOpenAmt, pivot = F_PIVOT_MOUTH) }) {
                    drawPath(p.mouthOpen, FDark)
                    ovalF(FPeach, 256f, 318f, 13f, 8f)
                }
            }
            if (sadAmt > 0.05f) {
                drawPath(p.mouthFrown, FDark.copy(alpha = sadAmt), style = F_CURVE_STROKE)
                drawCircle(FCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(189f, 217f))
                drawCircle(FCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(313f, 217f))
            }
        }
    }
}

// ── Whack-a-mole peek: head + chin + paws only, no body/tail ──────────────────
// Reuses the real head art; the chin is anchored at the box bottom so the head
// sits right on the hole's centre line, like the mole's body does.

@Composable
internal fun FoxPeekCanvas(
    modifier: Modifier = Modifier,
    happyTrigger: Int = 0,
    onHappyDone: () -> Unit = {},
) {
    val paths   = remember { FoxPaths() }
    val lidAnim = remember { Animatable(0f) }
    var showHappyEyes by remember { mutableStateOf(false) }

    // Blink loop (same rhythm as the full canvas)
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200L + Random.nextLong(3000L))
            lidAnim.animateTo(1f, tween(80))
            delay(30)
            lidAnim.animateTo(0f, tween(80))
            if (Random.nextFloat() < 0.2f) {
                delay(180)
                lidAnim.animateTo(1f, tween(80))
                delay(30)
                lidAnim.animateTo(0f, tween(80))
            }
        }
    }

    // Happy squint at round end
    LaunchedEffect(happyTrigger) {
        if (happyTrigger == 0) return@LaunchedEffect
        showHappyEyes = true
        delay(900)
        showHappyEyes = false
        onHappyDone()
    }

    Canvas(modifier = modifier) {
        // Head bounds in the 512 viewbox
        val xMin = 118f; val headW = 276f; val chinY = 332f
        // Head fills ~72% of the box width — chunkier peek for Foxie
        val s  = size.width * 0.72f / headW
        val tx = (size.width - headW * s) / 2f - xMin * s
        val ty = size.height - chinY * s
        withTransform({ translate(tx, ty); scale(s, s, pivot = Offset.Zero) }) {
            drawFoxHeadGroup(paths, 0f, 0f, lidAnim.value, 0f, 1f, showHappyEyes, 0f)
        }

        // Cream paws gripping the rim at the chin's sides
        val pawR  = size.width * 0.066f
        val pawY  = size.height - pawR * 0.35f
        val inkW  = size.width * 0.012f
        val edge  = Color(0x2E5A3320)
        listOf(-0.228f, 0.228f).forEach { fx ->
            val px = size.width / 2f + fx * size.width
            drawCircle(edge, pawR * 1.22f, Offset(px, pawY))
            drawCircle(FCream, pawR, Offset(px, pawY))
            drawLine(edge, Offset(px - pawR * 0.34f, pawY - pawR * 0.75f), Offset(px - pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
            drawLine(edge, Offset(px + pawR * 0.34f, pawY - pawR * 0.75f), Offset(px + pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
        }
    }
}

// ── Settings avatar: the real head art, centred and fitted inside a circle ────

@Composable
internal fun FoxHeadAvatar(modifier: Modifier = Modifier) {
    val paths = remember { FoxPaths() }
    Canvas(modifier = modifier) {
        drawHeadInCircle(HeadBounds(left = 118f, right = 394f, top = 70f, chin = 332f)) {
            drawFoxHeadGroup(paths, 0f, 0f, 0f, 0f, 1f, false, 0f)
        }
    }
}
