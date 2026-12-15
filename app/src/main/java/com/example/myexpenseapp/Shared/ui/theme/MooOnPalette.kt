package com.example.myexpenseapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.myexpenseapp.data.preferences.AppearanceStyle

/** Store the colours used by an app theme. */
@Immutable
data class MooOnPalette(
    val style: AppearanceStyle,val background: Color,val surface: Color,val raised: Color,
    val ink: Color,val muted: Color,val accent: Color,val onAccent: Color,
    val line: Color,val softLine: Color,val wave: Color,
    val hero: Color,val heroInk: Color,val heroMuted: Color,val highlight: Color,val sprite: Int
) {
    // The brightest source pixel still leaves normal text readable on the background.
    val backdropGlow: Color get()=lerp(background,if(style.dark)accent else wave,if(style.dark).22f else .28f)
    val negative: Color get()=if(style.dark)Color(0xFFFFA0A5) else Color(0xFFB63943)
    val positive: Color get()=if(style.dark)Color(0xFFA3D8A4) else Color(0xFF32723F)
    val peek: Int get()=when(style) {AppearanceStyle.SILVER->7;AppearanceStyle.ROSE->8;else->6}
    /** Build Material colours for the selected palette. */
    fun scheme(): ColorScheme {
        val base=if(style.dark)darkColorScheme() else lightColorScheme()
        return base.copy(
            primary=accent,onPrimary=onAccent,primaryContainer=raised,onPrimaryContainer=ink,
            secondary=muted,onSecondary=background,secondaryContainer=raised,onSecondaryContainer=ink,
            tertiary=positive,onTertiary=background,tertiaryContainer=raised,onTertiaryContainer=ink,
            background=background,onBackground=ink,surface=surface,onSurface=ink,
            surfaceVariant=raised,onSurfaceVariant=muted,surfaceTint=Color.Transparent,
            surfaceBright=raised,surfaceDim=background,surfaceContainerLowest=background,
            surfaceContainerLow=surface,surfaceContainer=surface,surfaceContainerHigh=raised,
            surfaceContainerHighest=raised,outline=line,outlineVariant=softLine,
            inverseSurface=if(style.dark)Color(0xFFFFF5E6) else Color(0xFF2B1C15),
            inverseOnSurface=if(style.dark)Color(0xFF38251C) else Color(0xFFFFF3E2),
            inversePrimary=accent,scrim=Color(0xFF160E0B),
            error=negative,onError=if(style.dark)Color(0xFF341316) else Color.White,
            errorContainer=if(style.dark)Color(0xFF4D252B) else Color(0xFFFFE4E5),
            onErrorContainer=if(style.dark)Color(0xFFFFD7D9) else Color(0xFF78232E)
        )
    }
}

/** Choose the palette for the current appearance. */
fun mooOnPalette(style: AppearanceStyle): MooOnPalette = when(style) {
    AppearanceStyle.CREAM -> MooOnPalette(style,Color(0xFFFCF6EF),Color(0xFFFFFAF3),Color(0xFFF8E8D2),
        Color(0xFF492D19),Color(0xFF80634D),Color(0xFF75441F),Color(0xFFFFF9EF),
        Color(0xFFA37F5D),Color(0xFFE4D0B7),Color(0xFFF7E0C1),
        Color(0xFFFFF3E3),Color(0xFF4B2B14),Color(0xFF856548),Color(0xFFFFE2A7),0)
    AppearanceStyle.COCOA -> MooOnPalette(style,Color(0xFF2B1B14),Color(0xFF3C2A21),Color(0xFF4B352A),
        Color(0xFFFFF0DC),Color(0xFFD7BEA8),Color(0xFFFAD28E),Color(0xFF442610),
        Color(0xFF9B7D65),Color(0xFF715543),Color(0xFF4D3427),
        Color(0xFFFFF0DB),Color(0xFF4D2C14),Color(0xFF86664A),Color(0xFFFFDEA0),0)
    AppearanceStyle.GOLD -> MooOnPalette(style,Color(0xFF0E0D0A),Color(0xFF1B1812),Color(0xFF2A2319),
        Color(0xFFFFF3D4),Color(0xFFCDBD98),Color(0xFFF5C65F),Color(0xFF2D1E0B),
        Color(0xFFB99349),Color(0xFF5F4D2E),Color(0xFF302715),
        Color(0xFF18150F),Color(0xFFFFE3A0),Color(0xFFD8C7A3),Color(0xFF56401C),1)
    AppearanceStyle.ROSE -> MooOnPalette(style,Color(0xFFFFEEEE),Color(0xFFFFF8F2),Color(0xFFFADDE2),
        Color(0xFF572D2D),Color(0xFF84575C),Color(0xFFAA3F64),Color.White,
        Color(0xFFB96780),Color(0xFFEBC5CF),Color(0xFFF9CBD6),
        Color(0xFFFFF6EF),Color(0xFF5F2F2B),Color(0xFF865957),Color(0xFFFFCCD9),2)
    AppearanceStyle.MACARON -> MooOnPalette(style,Color(0xFFFFF9EF),Color(0xFFFFFCF7),Color(0xFFEDE2F5),
        Color(0xFF30263C),Color(0xFF6F5E77),Color(0xFF795A98),Color.White,
        Color(0xFFA78DB9),Color(0xFFDCCFE4),Color(0xFFE4DDF1),
        Color(0xFFFFF8EE),Color(0xFF352C46),Color(0xFF756381),Color(0xFFE5DDF1),3)
    AppearanceStyle.SILVER -> MooOnPalette(style,Color(0xFF101112),Color(0xFF1E1F20),Color(0xFF303234),
        Color(0xFFF6F5F1),Color(0xFFC0C1BE),Color(0xFFD9DBDC),Color(0xFF202124),
        Color(0xFF9DA1A4),Color(0xFF494D50),Color(0xFF2B2D2F),
        Color(0xFF191A1B),Color(0xFFF9F9F7),Color(0xFFC3C5C6),Color(0xFF4B4E50),4)
    AppearanceStyle.ICE -> MooOnPalette(style,Color(0xFFEDF8FF),Color(0xFFF9FCFE),Color(0xFFDCEEF9),
        Color(0xFF19314F),Color(0xFF4E6B84),Color(0xFF2864A7),Color.White,
        Color(0xFF688EB7),Color(0xFFC5DDEB),Color(0xFFC9E6F8),
        Color(0xFFF6FBFF),Color(0xFF17395D),Color(0xFF4F6E89),Color(0xFFCBE9FF),5)
    AppearanceStyle.NAVY -> MooOnPalette(style,Color(0xFF0D182B),Color(0xFF16253E),Color(0xFF253B59),
        Color(0xFFEDF5FF),Color(0xFFB6C8DF),Color(0xFF9CCAFF),Color(0xFF102B4A),
        Color(0xFF7A9BBE),Color(0xFF405A78),Color(0xFF203D60),
        Color(0xFF172C49),Color(0xFFEDF5FF),Color(0xFFB9D0E8),Color(0xFF304F78),5)
}

val LocalMooOnPalette=staticCompositionLocalOf {mooOnPalette(AppearanceStyle.CREAM)}
