@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.example.myexpenseapp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.R

// Bundled SIL OFL Nunito works offline. Android supplies Chinese glyph fallback.
/** Bundled font used by the app's text. */
val MooOnFont=FontFamily(
    Font(R.font.nunito,FontWeight.Normal,variationSettings=FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.nunito,FontWeight.Medium,variationSettings=FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.nunito,FontWeight.SemiBold,variationSettings=FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.nunito,FontWeight.Bold,variationSettings=FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.nunito,FontWeight.ExtraBold,variationSettings=FontVariation.Settings(FontVariation.weight(800)))
)

private fun mooText(size: Int,line: Int,weight: FontWeight=FontWeight.Medium)=TextStyle(
    fontFamily=MooOnFont,fontWeight=weight,fontSize=size.sp,lineHeight=line.sp,
    letterSpacing=0.sp,fontFeatureSettings="tnum"
)

/** Text sizes and weights used across the app. */
val Typography=Typography(
    displayLarge=mooText(44,52,FontWeight.ExtraBold),
    displayMedium=mooText(36,44,FontWeight.ExtraBold),
    displaySmall=mooText(32,40,FontWeight.ExtraBold),
    headlineLarge=mooText(28,36,FontWeight.ExtraBold),
    headlineMedium=mooText(24,32,FontWeight.ExtraBold),
    headlineSmall=mooText(22,28,FontWeight.ExtraBold),
    titleLarge=mooText(20,28,FontWeight.Bold),
    titleMedium=mooText(16,24,FontWeight.Bold),
    titleSmall=mooText(14,20,FontWeight.Bold),
    bodyLarge=mooText(16,24),bodyMedium=mooText(14,22),bodySmall=mooText(12,18),
    labelLarge=mooText(14,20,FontWeight.Bold),labelMedium=mooText(12,18,FontWeight.SemiBold),
    labelSmall=mooText(12,16,FontWeight.SemiBold)
)

/** Corner shapes used by app components. */
val Shapes=Shapes(
    extraSmall=RoundedCornerShape(18.dp),small=RoundedCornerShape(12.dp),
    medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(24.dp),extraLarge=RoundedCornerShape(28.dp)
)
