package com.athif.dozzie

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import com.athif.dozzie.ui.theme.PeachFill
import com.athif.dozzie.ui.theme.SoftGrey
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MOCKUP_W        = 190.dp
private val MOCKUP_H        = 310.dp
private val BUBBLE_SIZE     = 72.dp
private const val TAP_THRESHOLD_PX = 15f

@Composable
fun FloatFreelyScreen(navController: NavController) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()
    val haptic  = LocalHapticFeedback.current

    var tapped     by remember { mutableStateOf(false) }
    var dragged    by remember { mutableStateOf(false) }
    var showSpeech by remember { mutableStateOf(false) }

    var bubbleX by remember { mutableFloatStateOf(0f) }
    var bubbleY by remember { mutableFloatStateOf(0f) }

    val bothDone = tapped && dragged

    fun proceedToAuth() {
        scope.launch {
            AppPreferences.setOnboardingDone(context, true)
            navController.navigate(Routes.AUTH) {
                popUpTo(Routes.FLOAT_FREELY) { inclusive = true }
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulse.animateFloat(
        initialValue  = 1f,
        targetValue   = 1.4f,
        animationSpec = infiniteRepeatable(
            animation  = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    val titleText = when {
        bothDone           -> "Float freely"
        tapped && !dragged -> "He says hi!"
        dragged && !tapped -> "Wheee!"
        else               -> "Try Dozzie out"
    }
    val bodyText = when {
        bothDone           -> "Dozzie hovers over any app. Tap him to ask about whatever is on your screen."
        tapped && !dragged -> "Now drag him around the screen."
        dragged && !tapped -> "Now give him a little tap."
        else               -> "Tap him, then drag him anywhere on the screen."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream)
            .systemBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Skip — top right
        Box(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick  = { proceedToAuth() },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Text(
                    text       = "Skip",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 15.sp,
                    color      = MutedText,
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.42f))

        // Phone mockup
        Box(
            modifier = Modifier
                .width(MOCKUP_W)
                .height(MOCKUP_H)
                .clip(RoundedCornerShape(28.dp))
                .border(3.dp, KoalaDark, RoundedCornerShape(28.dp))
                .background(Color.White),
        ) {
            // Chat bubbles filling the full phone
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Timestamp label
                Box(Modifier.width(64.dp).height(9.dp).clip(RoundedCornerShape(5.dp)).background(SoftGrey).align(Alignment.CenterHorizontally))
                // Row 1
                Box(Modifier.width(130.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(SoftGrey).align(Alignment.Start))
                // Row 2
                Box(Modifier.width(110.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(PeachFill).align(Alignment.End))
                // Row 3
                Box(Modifier.width(140.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(SoftGrey).align(Alignment.Start))
                // Row 4
                Box(Modifier.width(100.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(PeachFill).align(Alignment.End))
                // Row 5
                Box(Modifier.width(120.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(SoftGrey).align(Alignment.Start))
                // Row 6
                Box(Modifier.width(115.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(PeachFill).align(Alignment.End))
            }

            // Koala — draggable, no container
            val mockupWPx = with(androidx.compose.ui.platform.LocalDensity.current) { (MOCKUP_W - BUBBLE_SIZE).toPx() }
            val mockupHPx = with(androidx.compose.ui.platform.LocalDensity.current) { (MOCKUP_H - BUBBLE_SIZE).toPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) }
                    .align(Alignment.TopStart)
                    .wrapContentSize(),
            ) {
                // Pulse ring before first interaction
                if (!tapped && !dragged) {
                    Box(
                        modifier = Modifier
                            .size(BUBBLE_SIZE)
                            .scale(pulseScale)
                            .clip(RoundedCornerShape(50))
                            .background(KoalaDark.copy(alpha = 0.08f))
                            .align(Alignment.Center),
                    )
                }

                // Speech bubble
                if (showSpeech) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-30).dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(KoalaDark)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("Hey there!", color = KoalaCream, fontSize = 12.sp, fontFamily = Nunito)
                    }
                }

                // Koala head — no white pill, floats directly over content
                Box(
                    modifier = Modifier
                        .size(BUBBLE_SIZE)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (!tapped) {
                                        tapped = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showSpeech = true
                                        scope.launch {
                                            delay(1800)
                                            showSpeech = false
                                        }
                                    }
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            var dragTotal = 0f
                            detectDragGestures(
                                onDragStart = { dragTotal = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragTotal += dragAmount.getDistance()
                                    bubbleX = (bubbleX + dragAmount.x).coerceIn(0f, mockupWPx)
                                    bubbleY = (bubbleY + dragAmount.y).coerceIn(0f, mockupHPx)
                                },
                                onDragEnd = {
                                    if (dragTotal > TAP_THRESHOLD_PX && !dragged) dragged = true
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    KoalaHead(sizeDp = BUBBLE_SIZE)
                }
            }
        }

        Spacer(modifier = Modifier.height(56.dp))

        // Title
        Text(
            text       = titleText,
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 36.sp,
            color      = KoalaDark,
            textAlign  = TextAlign.Center,
            modifier   = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Subtitle
        Text(
            text       = bodyText,
            fontFamily = Nunito,
            fontWeight = FontWeight.Normal,
            fontSize   = 16.sp,
            color      = MutedText,
            textAlign  = TextAlign.Center,
            lineHeight = 24.sp,
            modifier   = Modifier.fillMaxWidth(0.84f),
        )

        Spacer(modifier = Modifier.height(64.dp))

        // Progress button — appears when both tap + drag done
        AnimatedVisibility(
            visible = bothDone,
            enter   = fadeIn() + scaleIn(initialScale = 0.9f),
        ) {
            PageProgressButton(
                count   = 2,
                current = 1,
                onClick = { proceedToAuth() },
            )
        }
        if (!bothDone) Spacer(Modifier.height(76.dp))

        Spacer(modifier = Modifier.weight(1f))
    }
}
