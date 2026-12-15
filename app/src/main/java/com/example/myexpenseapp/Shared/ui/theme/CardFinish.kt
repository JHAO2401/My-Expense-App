package com.example.myexpenseapp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import java.util.Locale

/** Check whether the card uses the built-in finish. */
fun isDefaultCardFinish(color: String?): Boolean = color?.uppercase(Locale.ROOT) in
    listOf(null, "#7968F2", "#7048E8", "#6750A4", "#6200EE", "#6C5CE7", "#00000000", "#302E37")

/** One finish controls the card, its illustration, ink, outline and amount highlight together. */
fun mooOnCardPalette(color: String?, appPalette: MooOnPalette): MooOnPalette {
    if (isDefaultCardFinish(color)) return appPalette
    val cream = mooOnPalette(AppearanceStyle.CREAM)
    return when (color?.uppercase(Locale.ROOT)) {
        "#3D4248" -> mooOnPalette(AppearanceStyle.SILVER)
        "#168AAD" -> mooOnPalette(AppearanceStyle.ICE)
        "#B63D52" -> mooOnPalette(AppearanceStyle.ROSE).copy(
            hero = Color(0xFFFFEBE9), heroInk = Color(0xFF642E38), heroMuted = Color(0xFF86525D),
            accent = Color(0xFFA73D55), line = Color(0xFFAE6375), highlight = Color(0xFFF1B6BE), sprite = 7)
        "#2E9D72" -> cream.copy(
            hero = Color(0xFFEAF5EC), heroInk = Color(0xFF234D3C), heroMuted = Color(0xFF527564),
            accent = Color(0xFF326C51), onAccent = Color.White, line = Color(0xFF638F76),
            highlight = Color(0xFFB5DEC1), sprite = 6)
        "#A97832" -> cream.copy(
            hero = Color(0xFFFFF1D7), heroInk = Color(0xFF563816), heroMuted = Color(0xFF85643C),
            accent = Color(0xFF896023), onAccent = Color.White, line = Color(0xFFB28B4D),
            highlight = Color(0xFFF2D18A), sprite = 8)
        "#68778D" -> cream.copy(
            hero = Color(0xFFF0F3F5), heroInk = Color(0xFF34404B), heroMuted = Color(0xFF5D6C78),
            accent = Color(0xFF536675), onAccent = Color.White, line = Color(0xFF8D9BA6),
            highlight = Color(0xFFCDD7E0), sprite = 4)
        "#B56992" -> mooOnPalette(AppearanceStyle.ROSE)
        else -> {
            // Retain unsupported historical/custom colours, with contrast chosen from the actual surface.
            val base = runCatching {
                val hex = requireNotNull(color).trim().removePrefix("#")
                require(hex.length == 6 || hex.length == 8)
                Color(hex.toLong(16) or if (hex.length == 6) 0xFF000000L else 0L)
            }.getOrDefault(appPalette.hero)
            val ink = if (base.luminance() > .40f) Color(0xFF20282E) else Color.White
            appPalette.copy(hero = base, heroInk = ink, heroMuted = ink.copy(alpha = .82f),
                accent = ink, onAccent = base, line = ink.copy(alpha = .5f),
                highlight = lerp(base, ink, .22f))
        }
    }
}
