package com.athif.dozzie

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.athif.dozzie.ui.theme.BorderColor
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark

/** Full-width pill primary button — 56 dp tall, Fredoka SemiBold 18 sp. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = KoalaDark,
            contentColor   = KoalaCream,
            disabledContainerColor = KoalaDark.copy(alpha = 0.4f),
            disabledContentColor   = KoalaCream.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Text(
            text       = text,
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 18.sp,
        )
    }
}

/**
 * Page dot indicator.
 * Active dot = 26×8 dp pill in KoalaDark.
 * Inactive dot = 8 dp circle in BorderColor.
 */
@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            if (i == current) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(KoalaDark),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(BorderColor),
                )
            }
        }
    }
}

/**
 * Crops the top portion of KoalaCanvas to show just the head and ears.
 * Uses requiredSize so the canvas is always square regardless of the
 * clipping Box's height constraint; clipToBounds hides the bottom portion.
 */
@Composable
fun KoalaHead(
    sizeDp: Dp = 180.dp,
    modifier: Modifier = Modifier,
    blinkOnly: Boolean = false,
) {
    Box(
        modifier = modifier
            .width(sizeDp)
            .height(sizeDp * 0.68f)
            .clipToBounds(),
    ) {
        KoalaCanvas(
            modifier  = Modifier.requiredSize(sizeDp),
            blinkOnly = blinkOnly,
        )
    }
}
