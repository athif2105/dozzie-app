package com.athif.dozzie.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.athif.dozzie.R

val GoogleFontsProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage   = "com.google.android.gms",
    certificates      = R.array.com_google_android_gms_fonts_certs,
)

val Fredoka: FontFamily = FontFamily(
    Font(
        googleFont    = GoogleFont("Fredoka"),
        fontProvider  = GoogleFontsProvider,
        weight        = FontWeight.SemiBold,
    ),
)

val Nunito: FontFamily = FontFamily(
    Font(
        googleFont   = GoogleFont("Nunito"),
        fontProvider = GoogleFontsProvider,
        weight       = FontWeight.Normal,
    ),
    Font(
        googleFont   = GoogleFont("Nunito"),
        fontProvider = GoogleFontsProvider,
        weight       = FontWeight.Bold,
    ),
)
