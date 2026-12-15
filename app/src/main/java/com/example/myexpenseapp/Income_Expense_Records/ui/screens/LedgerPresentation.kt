package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** Choose colours for the wallet card. */
// Presentation only: stored card designs and category identifiers stay unchanged.
internal fun ledgerCardColors(hex: String?): List<Color> {
    val graphite = Color(0xFF4B3023)
    val base = when (hex?.uppercase()) {
        null, "#7968F2", "#7048E8", "#6750A4", "#6200EE", "#6C5CE7" -> graphite
        "#00000000" -> Color(0xFF2B302D)
        else -> runCatching {
            lerp(Color(android.graphics.Color.parseColor(hex)), Color(0xFF18231D), 0.48f)
        }.getOrDefault(graphite)
    }
    return listOf(base, lerp(base, Color(0xFF18201B), 0.22f))
}

internal val CardNegativeAmountColor = Color(0xFFFF6378)

/** An opaque name plate shared by every personal, group and payment card. */
@Composable
internal fun CardNameBadge(name: String, ink: Color, outline: Color, modifier: Modifier = Modifier,
    media: Boolean = false, tag: String = "card-name-badge",fill: Color=MaterialTheme.colorScheme.surface) {
    Surface(modifier.widthIn(max = 160.dp).testTag(tag), shape = RoundedCornerShape(10.dp),
        color = if(media)Color(0xFF303234) else fill, border = BorderStroke(1.dp, if (media) Color.White else outline)) {
        val style = MaterialTheme.typography.labelLarge.copy(color = ink, fontWeight = FontWeight.Bold)
        BasicText(name, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp),
            style = if (media) cardTextStyle(style) else style)
    }
}

/** Only this lower highlight is blurred; the live amount above it stays sharp. */
@Composable
internal fun CardAmountHighlight(tint: Color, modifier: Modifier = Modifier, media: Boolean = false,
    content: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.matchParentSize().padding(top = 14.dp, bottom = 2.dp)
            .blur(8.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            .background(if (media) Color(0xFF96969C).copy(alpha = .32f) else tint.copy(alpha = .58f),
                RoundedCornerShape(20.dp)))
        content()
    }
}

/** Shared by personal, group and split-payment cards; artwork remains visible behind live text. */
@Composable
internal fun PaymentCardScrim(modifier: Modifier = Modifier) {
    Box(modifier
        .background(Brush.verticalGradient(listOf(
            Color.Black.copy(alpha = .42f), Color.Black.copy(alpha = .38f), Color.Black.copy(alpha = .76f))))
        .background(Brush.horizontalGradient(listOf(
            Color.Black.copy(alpha = .42f), Color.Black.copy(alpha = .18f), Color.Transparent))))
}

/** Adjust text size for the card layout. */
@Composable
internal fun cardTextStyle(style: TextStyle): TextStyle = with(LocalDensity.current) {
    style.copy(shadow = Shadow(Color.Black.copy(alpha = .65f), Offset(0f, .5.dp.toPx()), 1.5.dp.toPx()))
}

/** Choose the icon for this category. */
internal fun categoryGlyph(icon: String): ExpenseIcon = when (icon) {
    "restaurant", "🍜", "🍔", "🍽️" -> ExpenseIcon.Restaurant
    "directions_car", "🚗" -> ExpenseIcon.Transport
    "shopping_bag", "🛍️" -> ExpenseIcon.Shopping
    "receipt", "🧾" -> ExpenseIcon.Bills
    "spa", "🌿" -> ExpenseIcon.Lifestyle
    "attach_money", "💰" -> ExpenseIcon.Wallet
    "card_giftcard", "🎁" -> ExpenseIcon.Gift
    "🏠" -> ExpenseIcon.House
    "✈️" -> ExpenseIcon.Flight
    "⚡" -> ExpenseIcon.Lightning
    "add", "✨" -> ExpenseIcon.Sparkles
    "pets", "🐾" -> ExpenseIcon.Pets
    else -> ExpenseIcon.Category
}

/** Show the icon for a transaction category. */
@Composable
internal fun CategoryGlyph(icon: String, modifier: Modifier = Modifier) {
    val glyph = categoryGlyph(icon)
    ExpenseIcon(glyph, modifier.size(24.dp).testTag("category-glyph-" + glyph.name.lowercase(java.util.Locale.ROOT)),
        LocalContentColor.current)
}
