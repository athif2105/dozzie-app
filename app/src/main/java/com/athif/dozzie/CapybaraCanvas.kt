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

private val CBody     = Color(0xFFC69A62)
private val CBelly    = Color(0xFFE6CDA2)
private val CDark     = Color(0xFF4A3222)
private val CEarInner = Color(0xFF9A7040)
private val CPeach    = Color(0xFFFFAE9E)
private val CCream    = Color(0xFFFDFBF7)

private val C_VIEWBOX        = 512f
private val C_PIVOT_SAD_HEAD = Offset(256f, 310f)
private val C_PIVOT_BROW_L   = Offset(184f, 172f)
private val C_PIVOT_BROW_R   = Offset(328f, 172f)
private val C_PIVOT_EYE_L    = Offset(184f, 194f)
private val C_PIVOT_EYE_R    = Offset(328f, 194f)
private val C_PIVOT_EAR_L    = Offset(166f, 146f)
private val C_PIVOT_EAR_R    = Offset(346f, 146f)
private val C_PIVOT_BODY    = Offset(256f, 452f)
private val C_PIVOT_MOUTH   = Offset(256f, 276f)
private val C_PIVOT_CHEEK_L = Offset(156f, 244f)
private val C_PIVOT_CHEEK_R = Offset(356f, 244f)
private val C_PIVOT_LID_L   = Offset(184f, 175f)
private val C_PIVOT_LID_R   = Offset(328f, 175f)

private suspend fun safeAnim(block: suspend () -> Unit) {
    try { block() } catch (e: CancellationException) {
        if (!currentCoroutineContext().isActive) throw e
    }
}

class CapybaraPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()
    val torso      = p("M 146 330 C 134 258 378 258 366 330 C 394 346 414 388 400 422 C 388 456 330 456 256 456 C 182 456 124 456 112 422 C 98 388 118 346 146 330 Z")
    val belly      = p("M 204 290 Q 256 276 308 290 C 328 340 320 398 256 408 C 192 398 184 340 204 290 Z")
    val head       = p("M 178 116 H 334 C 372 116 394 150 390 196 C 394 256 372 304 322 306 H 190 C 140 304 118 256 122 196 C 118 150 140 116 178 116 Z")
    val muzzle     = p("M 188 236 C 188 216 324 216 324 236 V 268 C 324 304 300 318 256 318 C 212 318 188 304 188 268 Z")
    val nose       = p("M 212 238 C 212 220 300 220 300 238 C 300 254 280 260 256 260 C 232 260 212 254 212 238 Z")
    val browL      = p("M 170 168 Q 184 163 198 168")
    val browR      = p("M 314 168 Q 328 163 342 168")
    val closedL    = p("M 170 192 Q 184 202 198 192")
    val closedR    = p("M 314 192 Q 328 202 342 192")
    val happyL     = p("M 170 198 Q 184 182 198 198")
    val happyR     = p("M 314 198 Q 328 182 342 198")
    val mouthSmile = p("M 242 276 Q 256 286 270 276")
    val mouthOpen  = p("M 230 276 Q 256 268 282 276 Q 284 320 256 320 Q 228 320 230 276 Z")
    val mouthFrown = p("M 242 288 Q 256 276 270 288")
}

@Composable
fun CapybaraCanvas(modifier: Modifier = Modifier, anticipate: Boolean = false, anticipateX: Float = 0f, overMouth: Boolean = false, eatTrigger: Int = 0, onMunchDone: () -> Unit = {}, happyTrigger: Int = 0, onHappyDone: () -> Unit = {}, sadTrigger: Int = 0, onSadDone: () -> Unit = {}, restTrigger: Int = 0, startAsleep: Boolean = false, onWakeUp: () -> Unit = {}, reduceMotion: Boolean = false, blinkOnly: Boolean = false, persistentSad: Boolean = false) {
    val paths = remember { CapybaraPaths() }
    val d: (Int) -> Int = { if (reduceMotion) maxOf(it / 3, 50) else it }

    val infinite = rememberInfiniteTransition(label = "capy_idle")
    val breatheX by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.015f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "capy_bx",
    )
    val breatheY by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.03f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "capy_by",
    )
    val headBobY by infinite.animateFloat(
        initialValue  = 0f,
        targetValue   = -2f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "capy_bob",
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
        val s = size.minDimension / C_VIEWBOX
        scale(s, pivot = Offset.Zero) {
            drawCapyBody(paths, breatheX, breatheY)
            drawCapyHeadGroup(
                paths, headBobY, sleepNod.value, lidAnim.value,
                mouthOpen.value, cheekPuff.value, showHappyEyes,
                maxOf(sadAnim.value, persistentSadAnim.value),
            )
            withTransform({ scale(breatheX, breatheY, pivot = C_PIVOT_BODY) }) {
                drawCapyArms()
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun DrawScope.ovalC(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
    drawOval(color, topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))

private val C_CURVE_STROKE = Stroke(width = 4.5f, cap = StrokeCap.Round)

private fun DrawScope.drawCapyArms() {
    drawLine(CBody, Offset(188f, 312f), Offset(226f, 354f), strokeWidth = 40f, cap = StrokeCap.Round)
    drawLine(CBody, Offset(324f, 312f), Offset(286f, 354f), strokeWidth = 40f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCapyBody(p: CapybaraPaths, breatheX: Float, breatheY: Float) {
    withTransform({ scale(breatheX, breatheY, pivot = C_PIVOT_BODY) }) {
        drawPath(p.torso, CBody)
        drawPath(p.belly, CBelly)
        // Left foot
        ovalC(CBody, 164f, 425f, 44f, 28f)
        drawCircle(CDark, 5f, Offset(148f, 422f))
        drawCircle(CDark, 5f, Offset(165f, 420f))
        drawCircle(CDark, 5f, Offset(182f, 422f))
        // Right foot
        ovalC(CBody, 348f, 425f, 44f, 28f)
        drawCircle(CDark, 5f, Offset(330f, 422f))
        drawCircle(CDark, 5f, Offset(347f, 420f))
        drawCircle(CDark, 5f, Offset(364f, 422f))
        // Neck
        ovalC(CBody, 256f, 305f, 96f, 46f)
    }
}

private fun DrawScope.drawCapyHeadGroup(
    p: CapybaraPaths,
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
            rotate(2f * sadAmt, pivot = C_PIVOT_SAD_HEAD)
        }) {
            // Ears with sad droop
            withTransform({ rotate(-14f * sadAmt, pivot = C_PIVOT_EAR_L) }) {
                drawCircle(CBody,     25f, Offset(160f, 124f))
                drawCircle(CEarInner, 12f, Offset(160f, 127f))
            }
            withTransform({ rotate(14f * sadAmt, pivot = C_PIVOT_EAR_R) }) {
                drawCircle(CBody,     25f, Offset(352f, 124f))
                drawCircle(CEarInner, 12f, Offset(352f, 127f))
            }

            // Head + muzzle
            drawPath(p.head, CBody)
            drawPath(p.muzzle, CBelly)

            // Cheeks
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = C_PIVOT_CHEEK_L) }) {
                ovalC(CPeach.copy(alpha = 0.85f), 156f, 244f, 22f, 14f)
            }
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = C_PIVOT_CHEEK_R) }) {
                ovalC(CPeach.copy(alpha = 0.85f), 356f, 244f, 22f, 14f)
            }

            // Whiskers
            drawCircle(CDark, 2.6f, Offset(212f, 276f))
            drawCircle(CDark, 2.6f, Offset(300f, 276f))
            drawCircle(CDark, 2.6f, Offset(206f, 288f))
            drawCircle(CDark, 2.6f, Offset(306f, 288f))

            // Left eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = C_PIVOT_EYE_L)
            }) {
                ovalC(CDark, 184f, 194f, 14f, 16f)
                drawCircle(CCream, 5f, Offset(187f, 190f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = C_PIVOT_LID_L) }) {
                        ovalC(CBody, 184f, 194f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyL, CDark.copy(alpha = fade), style = C_CURVE_STROKE)
                        else              drawPath(p.closedL, CDark.copy(alpha = fade), style = C_CURVE_STROKE)
                    }
                }
            }
            // Right eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = C_PIVOT_EYE_R)
            }) {
                ovalC(CDark, 328f, 194f, 14f, 16f)
                drawCircle(CCream, 5f, Offset(331f, 190f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = C_PIVOT_LID_R) }) {
                        ovalC(CBody, 328f, 194f, 17f, 19f)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyR, CDark.copy(alpha = fade), style = C_CURVE_STROKE)
                        else              drawPath(p.closedR, CDark.copy(alpha = fade), style = C_CURVE_STROKE)
                    }
                }
            }

            // Brows with sad inner-raise
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(-22f * sadAmt, pivot = C_PIVOT_BROW_L)
            }) {
                drawPath(p.browL, CDark, style = C_CURVE_STROKE)
            }
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(22f * sadAmt, pivot = C_PIVOT_BROW_R)
            }) {
                drawPath(p.browR, CDark, style = C_CURVE_STROKE)
            }

            // Nose + highlight
            drawPath(p.nose, CDark)
            ovalC(CCream.copy(alpha = 0.5f), 256f, 231f, 18f, 5f)

            // Mouth
            val smileAlpha = ((1f - mouthOpenAmt * 4f) * (1f - sadAmt)).coerceIn(0f, 1f)
            if (smileAlpha > 0f) drawPath(p.mouthSmile, CDark.copy(alpha = smileAlpha), style = C_CURVE_STROKE)
            if (mouthOpenAmt > 0.05f) {
                withTransform({ scale(1f, mouthOpenAmt, pivot = C_PIVOT_MOUTH) }) {
                    drawPath(p.mouthOpen, CDark)
                    ovalC(CPeach, 256f, 310f, 13f, 8f)
                }
            }
            if (sadAmt > 0.05f) {
                drawPath(p.mouthFrown, CDark.copy(alpha = sadAmt), style = C_CURVE_STROKE)
                drawCircle(CCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(179f, 201f))
                drawCircle(CCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(323f, 201f))
            }
        }
    }
}

// ── Whack-a-mole peek: head + chin + paws only, no body ───────────────────────
// Reuses the real head art; the chin is anchored at the box bottom so the head
// sits right on the hole's centre line, like the mole's body does.

@Composable
internal fun CapybaraPeekCanvas(
    modifier: Modifier = Modifier,
    happyTrigger: Int = 0,
    onHappyDone: () -> Unit = {},
) {
    val paths   = remember { CapybaraPaths() }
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
        val xMin = 118f; val headW = 276f; val chinY = 318f
        // Head fills ~66% of the box width — same bulk as the mole's body
        val s  = size.width * 0.66f / headW
        val tx = (size.width - headW * s) / 2f - xMin * s
        val ty = size.height - chinY * s
        withTransform({ translate(tx, ty); scale(s, s, pivot = Offset.Zero) }) {
            drawCapyHeadGroup(paths, 0f, 0f, lidAnim.value, 0f, 1f, showHappyEyes, 0f)
        }

        // Belly-cream paws gripping the rim at the chin's sides
        val pawR  = size.width * 0.066f
        val pawY  = size.height - pawR * 0.35f
        val inkW  = size.width * 0.012f
        val edge  = CDark.copy(alpha = 0.18f)
        listOf(-0.238f, 0.238f).forEach { fx ->
            val px = size.width / 2f + fx * size.width
            drawCircle(edge, pawR * 1.22f, Offset(px, pawY))
            drawCircle(CBelly, pawR, Offset(px, pawY))
            drawLine(edge, Offset(px - pawR * 0.34f, pawY - pawR * 0.75f), Offset(px - pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
            drawLine(edge, Offset(px + pawR * 0.34f, pawY - pawR * 0.75f), Offset(px + pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
        }
    }
}

// ── Settings avatar: the real head art, centred and fitted inside a circle ────

@Composable
internal fun CapybaraHeadAvatar(modifier: Modifier = Modifier) {
    val paths = remember { CapybaraPaths() }
    Canvas(modifier = modifier) {
        drawHeadInCircle(HeadBounds(left = 118f, right = 394f, top = 99f, chin = 318f)) {
            drawCapyHeadGroup(paths, 0f, 0f, 0f, 0f, 1f, false, 0f)
        }
    }
}
