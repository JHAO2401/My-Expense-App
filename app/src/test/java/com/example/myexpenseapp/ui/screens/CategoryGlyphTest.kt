package com.example.myexpenseapp.ui.screens

import org.junit.Assert.*
import org.junit.Test

class CategoryGlyphTest {
    @Test fun everyOfferedCategoryIconHasADistinctDrawing() {
        val glyphs=CATEGORY_AVATARS.map(::categoryGlyph)
        assertEquals(CATEGORY_AVATARS.size,glyphs.distinct().size)
        assertEquals(ExpenseIcon.Gift,categoryGlyph("🎁"))
        assertEquals(ExpenseIcon.Pets,categoryGlyph("🐾"))
        assertEquals(ExpenseIcon.Lifestyle,categoryGlyph("🌿"))
    }
    @Test fun storedIconNamesStillMatchTheirPickerChoices() {
        listOf("restaurant","directions_car","shopping_bag","receipt","spa",
            "attach_money","card_giftcard","add").forEach {stored->
            assertEquals(stored,categoryGlyph(stored),categoryGlyph(categoryAvatar(stored)))
        }
    }
}
