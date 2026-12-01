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

private val OBody    = Color(0xFF9A6B4B)
private val OBelly   = Color(0xFFEBD3B0)
private val ODark    = Color(0xFF33201A)
private val OPeach   = Color(0xFFFFAE9E)
private val OCream   = Color(0xFFFDFBF7)

private val O_VIEWBOX        = 512f
private val O_PIVOT_SAD_HEAD = Offset(256f, 310f)
private val O_PIVOT_BROW_L   = Offset(196f, 184f)
private val O_PIVOT_BROW_R   = Offset(316f, 184f)
private val O_PIVOT_EYE_L    = Offset(196f, 206f)
private val O_PIVOT_EYE_R    = Offset(316f, 206f)
private val O_PIVOT_EAR_L    = Offset(178f, 168f)
private val O_PIVOT_EAR_R    = Offset(334f, 168f)
private val O_PIVOT_BODY    = Offset(256f, 452f)
private val O_PIVOT_MOUTH   = Offset(256f, 266f)
private val O_PIVOT_CHEEK_L = Offset(182f, 248f)
private val O_PIVOT_CHEEK_R = Offset(330f, 248f)
private val O_PIVOT_LID_L   = Offset(196f, 187f)
private val O_PIVOT_LID_R   = Offset(316f, 187f)

private suspend fun safeAnim(block: suspend () -> Unit) {
    try { block() } catch (e: CancellationException) {
        if (!currentCoroutineContext().isActive) throw e
    }
}

class OtterPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()
    val torso      = p("M 150 330 C 140 260 372 260 362 330 C 388 345 410 385 396 420 C 384 455 330 455 256 455 C 182 455 128 455 116 420 C 102 385 124 345 150 330 Z")
    val belly      = p("M 206 290 Q 256 275 306 290 C 326 340 318 398 256 408 C 194 398 186 340 206 290 Z")
    val nose       = p("M 238 232 C 238 220 274 220 274 232 C 274 246 256 252 256 252 C 256 252 238 246 238 232 Z")
    val browL      = p("M 182 180 Q 196 175 210 180")
    val browR      = p("M 302 180 Q 316 175 330 180")
    val closedL    = p("M 182 204 Q 196 214 210 204")
    val closedR    = p("M 302 204 Q 316 214 330 204")
    val happyL     = p("M 182 210 Q 196 194 210 210")
    val happyR     = p("M 302 210 Q 316 194 330 210")
    val mouthSmile = p("M 244 266 Q 256 276 268 266")
    val mouthOpen  = p("M 232 266 Q 256 258 280 266 Q 282 310 256 310 Q 230 310 232 266 Z")
    val mouthFrown = p("M 244 278 Q 256 266 268 278")
}

@Composable
fun OtterCanvas(modifier: Modifier = Modifier, anticipate: Boolean = false, anticipateX: Float = 0f, overMouth: Boolean = false, eatTrigger: Int = 0, onMunchDone: () -> Unit = {}, happyTrigger: Int = 0, onHappyDone: () -> Unit = {}, sadTrigger: Int = 0, onSadDone: () -> Unit = {}, restTrigger: Int = 0, startAsleep: Boolean = false, onWakeUp: () -> Unit = {}, reduceMotion: Boolean = false, blinkOnly: Boolean = false, persistentSad: Boolean = false) {
    val paths = remember { OtterPaths() }
    val d: (Int) -> Int = { if (reduceMotion) maxOf(it / 3, 50) else it }

    val infinite = rememberInfiniteTransition(label = "otter_idle")
    val breatheX by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.015f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "otter_bx",
    )
    val breatheY by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.03f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "otter_by",
    )
    val headBobY by infinite.animateFloat(
        initialValue  = 0f,
        targetValue   = -2f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "otter_bob",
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
                    if (isSleeping || isBusy || isSadLocked) continue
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
                            isSleeping = false; lidAnim.snapTo(0f)
                            sleepNod.snapTo(0f); cheekPuff.snapTo(1f)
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
        val s = size.minDimension / O_VIEWBOX
        scale(s, pivot = Offset.Zero) {
            drawOtterBody(paths, breatheX, breatheY)
            drawOtterHeadGroup(
                paths, headBobY, sleepNod.value, lidAnim.value,
                mouthOpen.value, cheekPuff.value, showHappyEyes,
                maxOf(sadAnim.value, persistentSadAnim.value),
            )
            withTransform({ scale(breatheX, breatheY, pivot = O_PIVOT_BODY) }) {
                drawOtterArms()
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun DrawScope.ovalO(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
    drawOval(color, topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))

private val O_CURVE_STROKE = Stroke(width = 4.5f, cap = StrokeCap.Round)

private fun DrawScope.drawOtterArms() {
    drawLine(OBody, Offset(190f, 310f), Offset(226f, 352f), strokeWidth = 38f, cap = StrokeCap.Round)
    drawLine(OBody, Offset(322f, 310f), Offset(286f, 352f), strokeWidth = 38f, cap = StrokeCap.Round)
}

private fun DrawScope.drawOtterBody(p: OtterPaths, breatheX: Float, breatheY: Float) {
    withTransform({ scale(breatheX, breatheY, pivot = O_PIVOT_BODY) }) {
        drawPath(p.torso, OBody)
        drawPath(p.belly, OBelly)
        // Left foot
        ovalO(OBody, 166f, 424f, 42f, 28f)
        drawCircle(ODark, 4.5f, Offset(152f, 420f))
        drawCircle(ODark, 4.5f, Offset(168f, 418f))
        drawCircle(ODark, 4.5f, Offset(184f, 420f))
        // Right foot
        ovalO(OBody, 346f, 424f, 42f, 28f)
        drawCircle(ODark, 4.5f, Offset(332f, 420f))
        drawCircle(ODark, 4.5f, Offset(348f, 418f))
        drawCircle(ODark, 4.5f, Offset(364f, 420f))
        // Neck
        ovalO(OBody, 256f, 305f, 92f, 46f)
    }
}

private fun DrawScope.drawOtterHeadGroup(
    p: OtterPaths,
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
            rotate(2f * sadAmt, pivot = O_PIVOT_SAD_HEAD)
        }) {
            // Ears with sad droop
            withTransform({ rotate(-14f * sadAmt, pivot = O_PIVOT_EAR_L) }) {
                drawCircle(OBody,  34f, Offset(168f, 140f))
                drawCircle(OBelly, 16f, Offset(168f, 142f))
            }
            withTransform({ rotate(14f * sadAmt, pivot = O_PIVOT_EAR_R) }) {
                drawCircle(OBody,  34f, Offset(344f, 140f))
                drawCircle(OBelly, 16f, Offset(344f, 142f))
            }

            // Head + muzzle
            ovalO(OBody,  256f, 215f, 122f, 102f)
            ovalO(OBelly, 256f, 250f,  82f,  58f)

            // Cheeks
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = O_PIVOT_CHEEK_L) }) {
                ovalO(OPeach.copy(alpha = 0.85f), 182f, 248f, 24f, 15f)
            }
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = O_PIVOT_CHEEK_R) }) {
                ovalO(OPeach.copy(alpha = 0.85f), 330f, 248f, 24f, 15f)
            }

            // Whiskers
            drawCircle(ODark, 2.5f, Offset(226f, 258f))
            drawCircle(ODark, 2.5f, Offset(286f, 258f))
            drawCircle(ODark, 2.5f, Offset(220f, 268f))
            drawCircle(ODark, 2.5f, Offset(292f, 268f))

            // Left eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = O_PIVOT_EYE_L)
            }) {
                ovalO(ODark, 196f, 206f, 14f, 16f)
                drawCircle(OCream, 5f, Offset(199f, 202f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = O_PIVOT_LID_L) }) {
                        ovalO(OBody, 196f, 206f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyL, ODark.copy(alpha = fade), style = O_CURVE_STROKE)
                        else              drawPath(p.closedL, ODark.copy(alpha = fade), style = O_CURVE_STROKE)
                    }
                }
            }
            // Right eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = O_PIVOT_EYE_R)
            }) {
                ovalO(ODark, 316f, 206f, 14f, 16f)
                drawCircle(OCream, 5f, Offset(319f, 202f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = O_PIVOT_LID_R) }) {
                        ovalO(OBody, 316f, 206f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyR, ODark.copy(alpha = fade), style = O_CURVE_STROKE)
                        else              drawPath(p.closedR, ODark.copy(alpha = fade), style = O_CURVE_STROKE)
                    }
                }
            }

            // Brows with sad inner-raise
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(-22f * sadAmt, pivot = O_PIVOT_BROW_L)
            }) {
                drawPath(p.browL, ODark, style = O_CURVE_STROKE)
            }
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(22f * sadAmt, pivot = O_PIVOT_BROW_R)
            }) {
                drawPath(p.browR, ODark, style = O_CURVE_STROKE)
            }

            // Nose + highlight
            drawPath(p.nose, ODark)
            ovalO(OCream.copy(alpha = 0.7f), 256f, 229f, 8f, 4.5f)

            // Mouth
            val smileAlpha = ((1f - mouthOpenAmt * 4f) * (1f - sadAmt)).coerceIn(0f, 1f)
            if (smileAlpha > 0f) drawPath(p.mouthSmile, ODark.copy(alpha = smileAlpha), style = O_CURVE_STROKE)
            if (mouthOpenAmt > 0.05f) {
                withTransform({ scale(1f, mouthOpenAmt, pivot = O_PIVOT_MOUTH) }) {
                    drawPath(p.mouthOpen, ODark)
                    ovalO(OPeach, 256f, 300f, 13f, 8f)
                }
            }
            if (sadAmt > 0.05f) {
                drawPath(p.mouthFrown, ODark.copy(alpha = sadAmt), style = O_CURVE_STROKE)
                drawCircle(OCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(191f, 213f))
                drawCircle(OCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(311f, 213f))
            }
        }
    }
}

// ── Whack-a-mole peek: head + chin + paws only, no body ───────────────────────
// Reuses the real head art; the chin is anchored at the box bottom so the head
// sits right on the hole's centre line, like the mole's body does.

@Composable
internal fun OtterPeekCanvas(
    modifier: Modifier = Modifier,
    happyTrigger: Int = 0,
    onHappyDone: () -> Unit = {},
) {
    val paths   = remember { OtterPaths() }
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
        val xMin = 134f; val headW = 244f; val chinY = 317f
        // Head fills ~66% of the box width — same bulk as the mole's body
        val s  = size.width * 0.66f / headW
        val tx = (size.width - headW * s) / 2f - xMin * s
        val ty = size.height - chinY * s
        withTransform({ translate(tx, ty); scale(s, s, pivot = Offset.Zero) }) {
            drawOtterHeadGroup(paths, 0f, 0f, lidAnim.value, 0f, 1f, showHappyEyes, 0f)
        }

        // Cream paws gripping the rim at the chin's sides
        val pawR  = size.width * 0.066f
        val pawY  = size.height - pawR * 0.35f
        val inkW  = size.width * 0.012f
        val edge  = ODark.copy(alpha = 0.18f)
        listOf(-0.220f, 0.220f).forEach { fx ->
            val px = size.width / 2f + fx * size.width
            drawCircle(edge, pawR * 1.22f, Offset(px, pawY))
            drawCircle(OCream, pawR, Offset(px, pawY))
            drawLine(edge, Offset(px - pawR * 0.34f, pawY - pawR * 0.75f), Offset(px - pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
            drawLine(edge, Offset(px + pawR * 0.34f, pawY - pawR * 0.75f), Offset(px + pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
        }
    }
}

// ── Settings avatar: the real head art, centred and fitted inside a circle ────

@Composable
internal fun OtterHeadAvatar(modifier: Modifier = Modifier) {
    val paths = remember { OtterPaths() }
    Canvas(modifier = modifier) {
        drawHeadInCircle(HeadBounds(left = 134f, right = 378f, top = 106f, chin = 317f)) {
            drawOtterHeadGroup(paths, 0f, 0f, 0f, 0f, 1f, false, 0f)
        }
    }
}
