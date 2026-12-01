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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.KoalaGrey
import com.athif.dozzie.ui.theme.KoalaPeach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random

// Leaf colours (eucalyptus grey-green)
private val LeafGreen = Color(0xFF8BAD72)
private val LeafVein  = Color(0xFF5E7A46)

private val K_PIVOT_SAD_HEAD = Offset(256f, 310f)
private val K_PIVOT_BROW_L   = Offset(202f, 194f)
private val K_PIVOT_BROW_R   = Offset(310f, 194f)
private val K_PIVOT_EYE_L    = Offset(202f, 216f)
private val K_PIVOT_EYE_R    = Offset(310f, 216f)
private val K_PIVOT_EAR_L    = Offset(150f, 215f)
private val K_PIVOT_EAR_R    = Offset(362f, 215f)

@Composable
fun KoalaCanvas(modifier: Modifier = Modifier, blinkOnly: Boolean = false, anticipate: Boolean = false, anticipateX: Float = 0f, overMouth: Boolean = false, eatTrigger: Int = 0, onMunchDone: () -> Unit = {}, happyTrigger: Int = 0, onHappyDone: () -> Unit = {}, sadTrigger: Int = 0, onSadDone: () -> Unit = {}, restTrigger: Int = 0, startAsleep: Boolean = false, onWakeUp: () -> Unit = {}, reduceMotion: Boolean = false, persistentSad: Boolean = false) {
    val paths = remember { KoalaPaths() }
    val d: (Int) -> Int = { if (reduceMotion) maxOf(it / 3, 50) else it }

    // ── 1. BREATHING — runs forever, no state to manage ──────────────────────
    // rememberInfiniteTransition groups values that animate continuously.
    // Each animateFloat goes from its initialValue to targetValue and back,
    // forever, at the speed and easing we set.
    val infinite = rememberInfiniteTransition(label = "koala_idle")

    val breatheX by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = if (blinkOnly) 1f else 1.015f,
        animationSpec = infiniteRepeatable(
            animation  = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe_x",
    )
    val breatheY by infinite.animateFloat(
        initialValue  = 1f,
        targetValue   = if (blinkOnly) 1f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation  = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe_y",
    )
    val headBobY by infinite.animateFloat(
        initialValue  = 0f,
        targetValue   = if (blinkOnly) 0f else -2f,
        animationSpec = infiniteRepeatable(
            animation  = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "head_bob",
    )

    // ── 2. ANIMATABLE STATE — values the blink + eat coroutines control ───────
    // Animatable is a float you animate imperatively: call animateTo() in a
    // coroutine and it smoothly moves there, suspending until it arrives.
    val lidAnim      = remember { Animatable(0f) }   // 0=open, 1=closed
    val mouthOpen    = remember { Animatable(0f) }   // 0=smile, 1=fully open
    val cheekPuff    = remember { Animatable(1f) }   // 1=normal, 1.18=puffed
    // Each arm is independent: 0=resting, 1=raised to mouth
    val armRaiseL    = remember { Animatable(0f) }
    val armRaiseR    = remember { Animatable(0f) }
    // How far the head nods downward when falling asleep (0=upright)
    val sleepNod     = remember { Animatable(0f) }
    val sadAnim      = remember { Animatable(0f) }
    val persistentSadAnim = remember { Animatable(if (persistentSad) 1f else 0f) }

    // Leaf position, size, and bite progress
    val leafScale        = remember { Animatable(0f) }
    val leafX            = remember { Animatable(KoalaRig.LEAF_REST_X) }
    val leafY            = remember { Animatable(KoalaRig.LEAF_REST_Y) }
    val leafAngle        = remember { Animatable(KoalaRig.LEAF_REST_ANGLE) }
    // 0 = uneaten (full leaf visible), 1 = fully eaten (nothing visible).
    // Each of the 5 bites advances this by 0.2, clipping the leaf from the
    // bottom (mouth end) upward so it looks like it's being bitten through.
    val leafBiteProgress = remember { Animatable(0f) }

    // Flags — prevent animations from overlapping each other
    var isEating       by remember { mutableStateOf(false) }
    var isSleeping     by remember { mutableStateOf(false) }
    var isRestMode     by remember { mutableStateOf(false) }
    var showHappyEyes  by remember { mutableStateOf(false) }
    var isSadLocked    by remember { mutableStateOf(persistentSad) }
    LaunchedEffect(persistentSad) { isSadLocked = persistentSad }
    LaunchedEffect(persistentSad, showHappyEyes) {
        persistentSadAnim.animateTo(if (persistentSad && !showHappyEyes) 1f else 0f, tween(400))
    }

    // ── 3. COROUTINE LOOPS — blink and eat run concurrently ──────────────────
    // LaunchedEffect(Unit) starts ONE coroutine when the composable first appears.
    // Inside it, we launch two child coroutines that run at the same time.
    LaunchedEffect(Unit) {
      supervisorScope {

        // ── Blink loop ──────────────────────────────────────────────────────
        launch {
            while (true) {
                delay(2200L + Random.nextLong(3000L))
                if (isEating || isSleeping) continue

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

        // ── Eat loop ────────────────────────────────────────────────────────
        if (!blinkOnly) launch {
            while (true) {
                delay(8000L + Random.nextLong(5000L))
                if (isSleeping || isSadLocked) continue
                isEating = true

                leafScale.snapTo(0f)
                leafBiteProgress.snapTo(0f)
                leafX.snapTo(KoalaRig.LEAF_REST_X)
                leafY.snapTo(KoalaRig.LEAF_REST_Y)
                leafAngle.snapTo(KoalaRig.LEAF_REST_ANGLE)
                showHappyEyes = false

                // Phase 1: leaf appears
                leafScale.animateTo(1f, tween(300))

                // Phase 2: leaf + both arms move to mouth together
                kotlinx.coroutines.coroutineScope {
                    launch { leafX.animateTo(KoalaRig.LEAF_EAT_X, tween(420)) }
                    launch { leafY.animateTo(KoalaRig.LEAF_EAT_Y, tween(420)) }
                    launch { leafAngle.animateTo(KoalaRig.LEAF_EAT_ANGLE, tween(420)) }
                    launch { armRaiseL.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                    launch { armRaiseR.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
                }
                kotlinx.coroutines.coroutineScope {
                    launch { lidAnim.animateTo(1f, tween(150)) }
                    launch { mouthOpen.animateTo(1f, tween(200)) }
                }

                // Phase 3: chew 5 times
                repeat(5) { bite ->
                    val nextBiteProgress = (bite + 1) * 0.2f
                    kotlinx.coroutines.coroutineScope {
                        launch { mouthOpen.animateTo(0.12f, tween(130)) }
                        launch { cheekPuff.animateTo(1.18f, tween(110)) }
                        launch { leafBiteProgress.animateTo(nextBiteProgress, tween(170)) }
                    }
                    kotlinx.coroutines.coroutineScope {
                        launch { mouthOpen.animateTo(0.85f, tween(130)) }
                        launch { cheekPuff.animateTo(1f, tween(130)) }
                    }
                }

                // Phase 4: swallow
                kotlinx.coroutines.coroutineScope {
                    launch { mouthOpen.animateTo(0f, tween(180)) }
                    launch { leafScale.animateTo(0f, tween(140)) }
                }

                // Phase 4b: both arms lower
                kotlinx.coroutines.coroutineScope {
                    launch { armRaiseL.animateTo(0f, tween(400, easing = FastOutSlowInEasing)) }
                    launch { armRaiseR.animateTo(0f, tween(400, easing = FastOutSlowInEasing)) }
                }

                // Phase 4c: gulp pulse
                cheekPuff.animateTo(1.14f, tween(140))
                cheekPuff.animateTo(1f,    tween(180))

                // Phase 5: happy face
                lidAnim.animateTo(0f, tween(200))
                delay(100)
                showHappyEyes = true
                lidAnim.animateTo(1f, tween(200))
                delay(1200)

                // Phase 6: return to idle
                showHappyEyes = false
                lidAnim.animateTo(0f, tween(300))
                isEating = false
            }
        }

        // ── Sleep loop ───────────────────────────────────────────────────────
        if (!blinkOnly) launch {
            while (true) {
                delay(22000L + Random.nextLong(12000L))
                if (isEating || isRestMode || isSadLocked) continue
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

      } // end supervisorScope
    }

    // ── 4. CANVAS — reads all the current values and draws each frame ─────────
    LaunchedEffect(anticipate) {
        mouthOpen.animateTo(if (anticipate) 0.65f else 0f, tween(300))
    }

    LaunchedEffect(eatTrigger) {
        if (eatTrigger == 0) return@LaunchedEffect
        isEating = true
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
            if (!isActive) isEating = false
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
            isEating = false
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
        val s = size.minDimension / KoalaRig.VIEWBOX
        scale(s, pivot = Offset.Zero) {

            drawBody(
                p             = paths,
                breatheScaleX = breatheX,
                breatheScaleY = breatheY,
            )

            drawHeadGroup(
                p             = paths,
                headBobY      = headBobY,
                sleepNodY     = sleepNod.value,
                lidScale      = lidAnim.value,
                mouthOpenAmt  = mouthOpen.value,
                cheekPuffAmt  = cheekPuff.value,
                showHappyEyes = showHappyEyes,
                sadAmt        = maxOf(sadAnim.value, persistentSadAnim.value),
            )

            // Leaf drawn before nails so the nails render on top of it,
            // making it look like the koala's hands are gripping the leaf.
            if (leafScale.value > 0f) {
                drawLeaf(
                    paths        = paths,
                    x            = leafX.value,
                    y            = leafY.value,
                    angleDeg     = leafAngle.value,
                    leafScale    = leafScale.value,
                    biteProgress = leafBiteProgress.value,
                )
            }

            // Arms + nails drawn last — on top of the leaf and the head.
            withTransform({ scale(breatheX, breatheY, pivot = KoalaRig.PIVOT_BODY) }) {
                drawArms(armRaiseL.value, armRaiseR.value)
                drawArmNails(armRaiseL.value, armRaiseR.value)
            }
        }
    }
}

private suspend fun safeAnim(block: suspend () -> Unit) {
    try { block() } catch (e: CancellationException) {
        if (!currentCoroutineContext().isActive) throw e
    }
}

// ── Path cache ────────────────────────────────────────────────────────────────
class KoalaPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

    val torso      = p(KoalaRig.PATH_TORSO)
    val belly      = p(KoalaRig.PATH_BELLY)
    val nose       = p(KoalaRig.PATH_NOSE)
    val browL      = p(KoalaRig.PATH_BROW_L)
    val browR      = p(KoalaRig.PATH_BROW_R)
    val closedL    = p(KoalaRig.PATH_CLOSED_L)
    val closedR    = p(KoalaRig.PATH_CLOSED_R)
    val happyL     = p(KoalaRig.PATH_HAPPY_L)
    val happyR     = p(KoalaRig.PATH_HAPPY_R)
    val mouthSmile = p(KoalaRig.PATH_MOUTH_SMILE)
    val mouthOpen  = p(KoalaRig.PATH_MOUTH_OPEN)
    val mouthFrown = p("M 244 292 Q 256 280 268 292")
    val leaf       = p(KoalaRig.PATH_LEAF)
    val leafVein   = p(KoalaRig.PATH_LEAF_VEIN)
}

// ── Drawing helpers ───────────────────────────────────────────────────────────
private fun DrawScope.oval(
    color: Color, cx: Float, cy: Float, rx: Float, ry: Float,
) = drawOval(color, topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))

private val CURVE_STROKE = Stroke(width = 4.5f, cap = StrokeCap.Round)
private val VEIN_STROKE  = Stroke(width = 2f,   cap = StrokeCap.Round)

// ── Leaf ──────────────────────────────────────────────────────────────────────
private fun DrawScope.drawLeaf(
    paths: KoalaPaths,
    x: Float,
    y: Float,
    angleDeg: Float,
    leafScale: Float,
    biteProgress: Float,   // 0=full leaf, 1=fully eaten
) {
    // The leaf path spans y = -28 (tip) to y = +28 (base near mouth).
    // We clip from the tip downward as biteProgress increases, so the leaf
    // disappears from top to bottom.
    // At biteProgress=0: clipTop=-32  → full leaf visible.
    // At biteProgress=1: clipTop=+32  → nothing visible (top edge past the base).
    val clipTop = -32f + biteProgress * 64f

    withTransform({
        translate(left = x, top = y)
        rotate(angleDeg, pivot = Offset.Zero)
        // 2f multiplier makes the leaf noticeably larger in the 512-unit space
        scale(leafScale * 2f, pivot = Offset.Zero)
    }) {
        clipRect(left = -25f, top = clipTop, right = 25f, bottom = 32f) {
            drawPath(paths.leaf,     LeafGreen)
            drawPath(paths.leafVein, LeafVein, style = VEIN_STROKE)
        }
    }
}

// ── Body ──────────────────────────────────────────────────────────────────────
private fun DrawScope.drawBody(
    p: KoalaPaths,
    breatheScaleX: Float,
    breatheScaleY: Float,
) {
    withTransform({
        scale(breatheScaleX, breatheScaleY, pivot = KoalaRig.PIVOT_BODY)
    }) {
        drawPath(p.torso, KoalaGrey)
        drawPath(p.belly, KoalaCream)

        fun drawFoot(cx: Float, cy: Float) {
            oval(KoalaGrey, cx, cy, 42f, 28f)
            oval(KoalaCream, cx, cy, 26f, 16f)
            drawCircle(KoalaDark, 4.5f, Offset(cx - 16f, cy - 6f))
            drawCircle(KoalaDark, 4.5f, Offset(cx,       cy - 8f))
            drawCircle(KoalaDark, 4.5f, Offset(cx + 16f, cy - 6f))
        }
        drawFoot(KoalaRig.FOOT_L_CX, KoalaRig.FOOT_L_CY)
        drawFoot(KoalaRig.FOOT_R_CX, KoalaRig.FOOT_R_CY)

        oval(KoalaGrey, KoalaRig.NECK_CX, KoalaRig.NECK_CY, KoalaRig.NECK_RX, KoalaRig.NECK_RY)
    }
}

// ── Arms ──────────────────────────────────────────────────────────────────────
// Drawn after the leaf so the arms appear in front of it.
private fun DrawScope.drawArms(armRaiseL: Float, armRaiseR: Float) {
    val lEndX = KoalaRig.ARM_L_END_REST_X + (KoalaRig.ARM_L_END_LIFT_X - KoalaRig.ARM_L_END_REST_X) * armRaiseL
    val lEndY = KoalaRig.ARM_L_END_REST_Y + (KoalaRig.ARM_L_END_LIFT_Y - KoalaRig.ARM_L_END_REST_Y) * armRaiseL
    val rEndX = KoalaRig.ARM_R_END_REST_X + (KoalaRig.ARM_R_END_LIFT_X - KoalaRig.ARM_R_END_REST_X) * armRaiseR
    val rEndY = KoalaRig.ARM_R_END_REST_Y + (KoalaRig.ARM_R_END_LIFT_Y - KoalaRig.ARM_R_END_REST_Y) * armRaiseR

    drawLine(KoalaGrey, Offset(184f, 300f), Offset(lEndX, lEndY),
        strokeWidth = 40f, cap = StrokeCap.Round)
    drawLine(KoalaGrey, Offset(328f, 300f), Offset(rEndX, rEndY),
        strokeWidth = 40f, cap = StrokeCap.Round)
}

// ── Arm nails ─────────────────────────────────────────────────────────────────
// Drawn separately from drawBody so they can be called AFTER drawHeadGroup,
// ensuring they always appear on top of the head (even when arms are raised).
private fun DrawScope.drawArmNails(armRaiseL: Float, armRaiseR: Float) {
    val lEndX = KoalaRig.ARM_L_END_REST_X + (KoalaRig.ARM_L_END_LIFT_X - KoalaRig.ARM_L_END_REST_X) * armRaiseL
    val lEndY = KoalaRig.ARM_L_END_REST_Y + (KoalaRig.ARM_L_END_LIFT_Y - KoalaRig.ARM_L_END_REST_Y) * armRaiseL
    val rEndX = KoalaRig.ARM_R_END_REST_X + (KoalaRig.ARM_R_END_LIFT_X - KoalaRig.ARM_R_END_REST_X) * armRaiseR
    val rEndY = KoalaRig.ARM_R_END_REST_Y + (KoalaRig.ARM_R_END_LIFT_Y - KoalaRig.ARM_R_END_REST_Y) * armRaiseR

    fun drawNails(shX: Float, shY: Float, tipX: Float, tipY: Float) {
        val dirX = tipX - shX
        val dirY = tipY - shY
        val len  = sqrt(dirX * dirX + dirY * dirY)
        val ux   =  dirX / len
        val uy   =  dirY / len
        val px   = -uy
        val py   =  ux
        for (i in -1..1) {
            drawCircle(KoalaDark, 4.5f, Offset(tipX + ux * 16f + px * i * 11f, tipY + uy * 16f + py * i * 11f))
        }
    }
    drawNails(184f, 300f, lEndX, lEndY)
    drawNails(328f, 300f, rEndX, rEndY)
}

// ── Head group ────────────────────────────────────────────────────────────────
private fun DrawScope.drawHeadGroup(
    p: KoalaPaths,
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
            rotate(2f * sadAmt, pivot = K_PIVOT_SAD_HEAD)
        }) {
            // Ears with sad droop
            withTransform({ rotate(-14f * sadAmt, pivot = K_PIVOT_EAR_L) }) {
                drawCircle(KoalaGrey,  76f, Offset(140f, 170f))
                drawCircle(KoalaCream, 50f, Offset(140f, 170f))
                drawCircle(KoalaPeach, 28f, Offset(140f, 170f))
            }
            withTransform({ rotate(14f * sadAmt, pivot = K_PIVOT_EAR_R) }) {
                drawCircle(KoalaGrey,  76f, Offset(372f, 170f))
                drawCircle(KoalaCream, 50f, Offset(372f, 170f))
                drawCircle(KoalaPeach, 28f, Offset(372f, 170f))
            }

            oval(KoalaGrey, KoalaRig.HEAD_CX, KoalaRig.HEAD_CY, KoalaRig.HEAD_RX, KoalaRig.HEAD_RY)

            // Cheeks
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = KoalaRig.PIVOT_CHEEK_L) }) {
                oval(KoalaPeach, KoalaRig.CHEEK_L_CX, KoalaRig.CHEEK_L_CY, KoalaRig.CHEEK_L_RX, KoalaRig.CHEEK_L_RY)
            }
            withTransform({ scale(cheekPuffAmt, cheekPuffAmt, pivot = KoalaRig.PIVOT_CHEEK_R) }) {
                oval(KoalaPeach, KoalaRig.CHEEK_R_CX, KoalaRig.CHEEK_R_CY, KoalaRig.CHEEK_R_RX, KoalaRig.CHEEK_R_RY)
            }

            // Left eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = K_PIVOT_EYE_L)
            }) {
                oval(KoalaDark, KoalaRig.EYE_L_CX, KoalaRig.EYE_L_CY, KoalaRig.EYE_L_RX, KoalaRig.EYE_L_RY)
                drawCircle(KoalaCream, 5f, Offset(205f, 212f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = KoalaRig.PIVOT_LID_L) }) {
                        oval(KoalaGrey, KoalaRig.LID_L_CX, KoalaRig.LID_L_CY, KoalaRig.LID_L_RX, KoalaRig.LID_L_RY)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyL, KoalaDark.copy(alpha = fade), style = CURVE_STROKE)
                        else              drawPath(p.closedL, KoalaDark.copy(alpha = fade), style = CURVE_STROKE)
                    }
                }
            }
            // Right eye + lid
            withTransform({
                translate(0f, 2f * sadAmt)
                scale(1f + 0.15f * sadAmt, 1f + 0.2f * sadAmt, pivot = K_PIVOT_EYE_R)
            }) {
                oval(KoalaDark, KoalaRig.EYE_R_CX, KoalaRig.EYE_R_CY, KoalaRig.EYE_R_RX, KoalaRig.EYE_R_RY)
                drawCircle(KoalaCream, 5f, Offset(313f, 212f))
                if (lidScale > 0f) {
                    withTransform({ scale(1f, lidScale, pivot = KoalaRig.PIVOT_LID_R) }) {
                        oval(KoalaGrey, KoalaRig.LID_R_CX, KoalaRig.LID_R_CY, KoalaRig.LID_R_RX, KoalaRig.LID_R_RY)
                    }
                    if (lidScale > 0.98f) {
                        val fade = ((lidScale - 0.98f) / 0.02f).coerceIn(0f, 1f)
                        if (showHappyEyes) drawPath(p.happyR, KoalaDark.copy(alpha = fade), style = CURVE_STROKE)
                        else              drawPath(p.closedR, KoalaDark.copy(alpha = fade), style = CURVE_STROKE)
                    }
                }
            }

            // Brows with sad inner-raise
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(-22f * sadAmt, pivot = K_PIVOT_BROW_L)
            }) {
                drawPath(p.browL, KoalaDark, style = CURVE_STROKE)
            }
            withTransform({
                translate(0f, -3f * sadAmt)
                rotate(22f * sadAmt, pivot = K_PIVOT_BROW_R)
            }) {
                drawPath(p.browR, KoalaDark, style = CURVE_STROKE)
            }

            drawPath(p.nose, KoalaDark)
            oval(KoalaCream, KoalaRig.NOSE_HL_CX, KoalaRig.NOSE_HL_CY, KoalaRig.NOSE_HL_RX, KoalaRig.NOSE_HL_RY)

            // Mouth
            val smileAlpha = ((1f - mouthOpenAmt * 4f) * (1f - sadAmt)).coerceIn(0f, 1f)
            if (smileAlpha > 0f) {
                drawPath(p.mouthSmile, KoalaDark.copy(alpha = smileAlpha), style = CURVE_STROKE)
            }
            if (mouthOpenAmt > 0.05f) {
                withTransform({ scale(1f, mouthOpenAmt, pivot = KoalaRig.PIVOT_MOUTH) }) {
                    drawPath(p.mouthOpen, KoalaDark)
                    oval(KoalaPeach, KoalaRig.TONGUE_CX, KoalaRig.TONGUE_CY, KoalaRig.TONGUE_RX, KoalaRig.TONGUE_RY)
                }
            }
            if (sadAmt > 0.05f) {
                drawPath(p.mouthFrown, KoalaDark.copy(alpha = sadAmt), style = CURVE_STROKE)
                drawCircle(KoalaCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(197f, 223f))
                drawCircle(KoalaCream.copy(alpha = sadAmt * 0.9f), 4f, Offset(305f, 223f))
            }
        }
    }
}

// ── Whack-a-mole peek: head + chin + paws only, no body ───────────────────────
// Reuses the real head art; the chin is anchored at the box bottom so the head
// sits right on the hole's centre line, like the mole's body does.

@Composable
internal fun KoalaPeekCanvas(
    modifier: Modifier = Modifier,
    happyTrigger: Int = 0,
    onHappyDone: () -> Unit = {},
) {
    val paths   = remember { KoalaPaths() }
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
        val xMin = 64f; val headW = 384f; val chinY = 333f
        // Head fills ~66% of the box width — same bulk as the mole's body
        val s  = size.width * 0.66f / headW
        val tx = (size.width - headW * s) / 2f - xMin * s
        val ty = size.height - chinY * s
        withTransform({ translate(tx, ty); scale(s, s, pivot = Offset.Zero) }) {
            drawHeadGroup(paths, 0f, 0f, lidAnim.value, 0f, 1f, showHappyEyes, 0f)
        }

        // Cream paws gripping the rim at the chin's sides
        val pawR  = size.width * 0.066f
        val pawY  = size.height - pawR * 0.35f
        val inkW  = size.width * 0.012f
        val edge  = KoalaDark.copy(alpha = 0.18f)
        listOf(-0.136f, 0.136f).forEach { fx ->
            val px = size.width / 2f + fx * size.width
            drawCircle(edge, pawR * 1.22f, Offset(px, pawY))
            drawCircle(KoalaCream, pawR, Offset(px, pawY))
            drawLine(edge, Offset(px - pawR * 0.34f, pawY - pawR * 0.75f), Offset(px - pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
            drawLine(edge, Offset(px + pawR * 0.34f, pawY - pawR * 0.75f), Offset(px + pawR * 0.34f, pawY - pawR * 0.15f), inkW, StrokeCap.Round)
        }
    }
}

// ── Settings avatar: the real head art, centred and fitted inside a circle ────

@Composable
internal fun KoalaHeadAvatar(modifier: Modifier = Modifier) {
    val paths = remember { KoalaPaths() }
    Canvas(modifier = modifier) {
        drawHeadInCircle(HeadBounds(left = 64f, right = 448f, top = 94f, chin = 333f)) {
            drawHeadGroup(paths, 0f, 0f, 0f, 0f, 1f, false, 0f)
        }
    }
}
