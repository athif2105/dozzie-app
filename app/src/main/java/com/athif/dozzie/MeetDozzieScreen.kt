package com.athif.dozzie

import android.graphics.PathMeasure
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.launch

@Composable
fun MeetDozzieScreen(navController: NavController) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    fun skipToAuth() {
        scope.launch {
            AppPreferences.setOnboardingDone(context, true)
            navController.navigate(Routes.AUTH) {
                popUpTo(Routes.MEET_DOZZIE) { inclusive = true }
            }
        }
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
                onClick  = { skipToAuth() },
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

        // Koala illustration
        KoalaCanvas(modifier = Modifier.size(264.dp))

        // Fixed gap — keeps text close to koala
        Spacer(modifier = Modifier.height(56.dp))

        // Title
        Text(
            text       = "Meet Dozzie",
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
            text       = "Tired of screenshots and translating?\nDozzie handles all that.",
            fontFamily = Nunito,
            fontWeight = FontWeight.Normal,
            fontSize   = 16.sp,
            color      = MutedText,
            textAlign  = TextAlign.Center,
            lineHeight = 24.sp,
            modifier   = Modifier.fillMaxWidth(0.84f),
        )

        Spacer(modifier = Modifier.height(64.dp))

        // Combined page-progress + next button
        PageProgressButton(
            count   = 2,
            current = 0,
            onClick = { navController.navigate(Routes.FLOAT_FREELY) },
        )

        // Flexible bottom padding
        Spacer(modifier = Modifier.weight(1f))
    }
}

/**
 * Rounded-square button that doubles as a page indicator.
 * A progress ring fills clockwise based on (current + 1) / count,
 * replacing the separate dots row.
 */
@Composable
fun PageProgressButton(
    count: Int,
    current: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(76.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.5.dp.toPx()
            val half     = strokePx / 2f
            val cornerPx = 22.dp.toPx()
            val gapPx    = 6.dp.toPx()   // gap at top-centre and bottom-centre

            val fullPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left         = half,
                        top          = half,
                        right        = size.width - half,
                        bottom       = size.height - half,
                        cornerRadius = CornerRadius(cornerPx),
                    )
                )
            }
            val pm       = PathMeasure(fullPath.asAndroidPath(), false)
            val totalLen = pm.length

            // The addRoundRect CW path starts at the top of the right edge and
            // goes: right↓ → bottom-right corner → bottom← → bottom-left corner
            //     → left↑ → top-left corner → top→ → top-right corner → back.
            // Compute where the top-centre and bottom-centre fall in path units.
            val pathWidth       = size.width - strokePx
            val straightLen     = pathWidth - 2f * cornerPx
            val quarterArcLen   = (Math.PI.toFloat() / 2f) * cornerPx
            val bottomCenterLen = 1.5f * straightLen + quarterArcLen
            val topCenterLen    = 3.5f * straightLen + 3f * quarterArcLen
            val halfGap         = gapPx / 2f

            val arcStyle  = Stroke(width = strokePx, cap = StrokeCap.Round)
            val activeCol = KoalaDark
            val trackCol  = KoalaDark.copy(alpha = 0.15f)

            // RIGHT arc (arc 0) — top-centre → bottom-centre (wraps around path start)
            val rightDstA = android.graphics.Path()
            val rightDstB = android.graphics.Path()
            pm.getSegment(topCenterLen + halfGap, totalLen, rightDstA, true)
            pm.getSegment(0f, bottomCenterLen - halfGap, rightDstB, true)
            val rightCombined = android.graphics.Path().apply {
                addPath(rightDstA)
                addPath(rightDstB)
            }
            drawPath(rightCombined.asComposePath(),
                color = if (0 <= current) activeCol else trackCol, style = arcStyle)

            // LEFT arc (arc 1) — bottom-centre → top-centre
            val leftDst = android.graphics.Path()
            pm.getSegment(bottomCenterLen + halfGap, topCenterLen - halfGap, leftDst, true)
            drawPath(leftDst.asComposePath(),
                color = if (1 <= current) activeCol else trackCol, style = arcStyle)
        }

        // Inner white rounded square with chevron
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector        = Icons.Filled.KeyboardArrowRight,
                contentDescription = "Next",
                tint               = KoalaDark,
                modifier           = Modifier.size(34.dp),
            )
        }
    }
}
