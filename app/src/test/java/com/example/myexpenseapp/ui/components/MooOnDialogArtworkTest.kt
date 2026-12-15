package com.example.myexpenseapp.ui.components

import androidx.compose.ui.graphics.lerp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.mooOnPalette
import org.junit.Assert.*
import org.junit.Test

class MooOnDialogArtworkTest {
    @Test fun everyPalettePreservesFurEarsCoinsOutlinesAndTransparency() {
        val warm=listOf(0xFFFFF6E8.toInt(),0xFFF5BBA8.toInt(),0xFFFFD56B.toInt(),0xFF4B2B1B.toInt(),0x00000000)
        AppearanceStyle.entries.forEach {style->
            val p=mooOnPalette(style)
            val accent=if(style.dark)p.accent else lerp(p.wave,p.accent,.28f)
            warm.forEach {pixel->assertEquals("Warm artwork must stay unchanged in "+style,pixel,recolourDialogAccessory(pixel,accent))}
            val translucentBlue=0x804E9DC7.toInt()
            assertEquals(128,recolourDialogAccessory(translucentBlue,accent) ushr 24)
        }
    }

    @Test fun blueAccessoriesReceiveDistinctThemeColours() {
        val colours=AppearanceStyle.entries.map {style->
            val p=mooOnPalette(style)
            recolourDialogAccessory(0xFF4E9DC7.toInt(),if(style.dark)p.accent else lerp(p.wave,p.accent,.28f))
        }
        assertEquals(AppearanceStyle.entries.size,colours.toSet().size)
    }
}
