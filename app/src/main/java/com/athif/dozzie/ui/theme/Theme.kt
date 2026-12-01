package com.athif.dozzie.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DozzieColors = lightColorScheme(
    primary          = KoalaDark,
    onPrimary        = KoalaCream,
    secondary        = KoalaPeach,
    background       = KoalaCream,
    surface          = KoalaCream,
    onBackground     = KoalaDark,
    onSurface        = KoalaDark,
)

private val DozzieTypography = Typography(
    // Fredoka SemiBold — titles
    displayLarge  = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 34.sp),
    displayMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 32.sp),
    displaySmall  = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 30.sp),
    headlineLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 28.sp),
    headlineMedium= TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
    headlineSmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    // Nunito — body
    bodyLarge     = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium    = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall     = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge    = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold,   fontSize = 17.sp),
    labelMedium   = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold,   fontSize = 15.sp),
    labelSmall    = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 13.sp),
)

@Composable
fun DozzieTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DozzieColors,
        typography  = DozzieTypography,
        content     = content,
    )
}
