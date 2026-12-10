package com.example.myexpenseapp.ui.screens

import androidx.compose.ui.graphics.Color
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.mooOnPalette
import com.example.myexpenseapp.ui.theme.mooOnCardPalette
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

class MooOnThemeTest {
    private fun luminance(color: Color): Double {
        fun linear(v: Float)=if(v<=.04045f)v/12.92 else ((v+.055)/1.055).pow(2.4)
        return .2126*linear(color.red)+.7152*linear(color.green)+.0722*linear(color.blue)
    }
    private fun contrast(a: Color,b: Color): Double {
        val first=luminance(a);val second=luminance(b)
        return (maxOf(first,second)+.05)/(minOf(first,second)+.05)
    }
    @Test fun allThemesKeepNormalTextAndActionsReadable() {
        AppearanceStyle.entries.forEach {style->
            val p=mooOnPalette(style)
            listOf(p.ink to p.background,p.ink to p.backdropGlow,p.muted to p.background,p.muted to p.backdropGlow,
                p.ink to p.surface,p.muted to p.surface,p.accent to p.surface,
                p.ink to p.raised,p.muted to p.raised,p.negative to p.background,p.negative to p.raised,p.negative to p.backdropGlow,
                p.positive to p.background,p.positive to p.surface,p.positive to p.raised,
                p.onAccent to p.accent,p.heroInk to p.hero,p.heroMuted to p.hero,p.negative to p.surface).forEach { (ink,fill)->
                assertTrue(style.name+" text contrast: "+contrast(ink,fill),contrast(ink,fill)>=4.5)
            }
        }
    }
    @Test fun smallBadgeIconsRemainReadableOnTintedAndLegacySurfacesInEveryTheme() {
        AppearanceStyle.entries.forEach {style->
            val p=mooOnPalette(style)
            val fills=listOf(p.raised,p.accent.copy(alpha=.14f),p.positive.copy(alpha=.14f),
                com.example.myexpenseapp.ui.theme.ExpenseGreenSoft,Color(0xFF74777C))
            for(background in fills) for(tint in listOf(p.accent,p.ink,p.positive,Color(0xFF2E7D32),p.ink.copy(alpha=.2f))) {
                val fill=com.example.myexpenseapp.ui.components.opaqueControlColour(background,p.surface)
                val ink=com.example.myexpenseapp.ui.components.readableIconColour(tint,fill,p.ink)
                assertEquals(1f,ink.alpha,0f)
                assertTrue(style.name+" badge contrast: "+contrast(ink,fill),contrast(ink,fill)>=4.5)
                val original=com.example.myexpenseapp.ui.components.opaqueControlColour(tint,fill)
                if(contrast(original,fill)>=4.5)assertEquals("Keep an already readable icon colour",original,ink)
            }
        }
    }

    @Test fun selectedCardDesignKeepsArtworkInkAndHighlightTogetherAcrossAppThemes() {
        val designs=listOf("#3D4248" to 4,"#168AAD" to 5,"#B63D52" to 7,"#2E9D72" to 6,
            "#A97832" to 8,"#68778D" to 4,"#B56992" to 2)
        designs.forEach { (color,sprite)->
            val expected=mooOnCardPalette(color,mooOnPalette(AppearanceStyle.CREAM))
            AppearanceStyle.entries.forEach {style->
                val finish=mooOnCardPalette(color,mooOnPalette(style))
                assertEquals(color+" artwork",sprite,finish.sprite)
                assertEquals(expected.heroInk,finish.heroInk)
                assertEquals(expected.highlight,finish.highlight)
                assertTrue(color+" amount contrast",contrast(finish.heroInk,finish.hero)>=4.5)
                assertTrue(color+" label contrast",contrast(finish.heroMuted,finish.hero)>=4.5)
            }
        }
    }
    @Test fun legacyDefaultCardsFollowTheAppWhileExplicitGraphiteRemainsGraphite() {
        AppearanceStyle.entries.forEach {style->
            val app=mooOnPalette(style)
            listOf(null,"#7968F2","#302E37","#00000000").forEach {color->
                assertEquals(app,mooOnCardPalette(color,app))
            }
            assertEquals(AppearanceStyle.SILVER,mooOnCardPalette("#3D4248",app).style)
        }
        val custom=mooOnCardPalette("#242A28",mooOnPalette(AppearanceStyle.CREAM))
        assertEquals(Color.White,custom.heroInk)
        assertTrue(contrast(custom.heroInk,custom.hero)>=4.5)
    }
    @Test fun restoredThemesRespectExistingLightDarkSettingsAndUnknownValues() {
        assertEquals(AppearanceStyle.CREAM,AppearanceStyle.restored(null,false))
        assertEquals(AppearanceStyle.COCOA,AppearanceStyle.restored(null,true))
        assertEquals(AppearanceStyle.ROSE,AppearanceStyle.restored("ROSE",false))
        assertEquals(AppearanceStyle.GOLD,AppearanceStyle.restored("GOLD",true))
        assertEquals(AppearanceStyle.NAVY,AppearanceStyle.restored("NAVY",true))
        assertEquals(AppearanceStyle.CREAM,AppearanceStyle.restored("NAVY",false))
        assertEquals(4,AppearanceStyle.entries.count {it.dark})
        assertEquals(4,AppearanceStyle.entries.count {!it.dark})
        assertEquals(AppearanceStyle.CREAM,AppearanceStyle.restored("GOLD",false))
        assertEquals(AppearanceStyle.COCOA,AppearanceStyle.restored("REMOVED_THEME",true))
    }
}
