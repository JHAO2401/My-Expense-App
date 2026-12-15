package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp

/** Show a compact wallet card label. */
@Composable
internal fun WalletCardChip(gold: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val edge = if (gold) Color(0xFF8F7138) else Color(0xFF73777C)
        val light = if (gold) Color(0xFFFFF2C8) else Color(0xFFFBFCFC)
        val medium = if (gold) Color(0xFFD3B36C) else Color(0xFFAFB4B8)
        val shade = if (gold) Color(0xFFAE8A45) else Color(0xFF8A9196)
        withTransform({ scale(size.width / 100f, size.height / 76f, Offset.Zero) }) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(shade, light, medium, light, medium),
                    start = Offset.Zero, end = Offset(92f, 76f)
                ),
                topLeft = Offset(1f, 1f),
                size = Size(98f, 74f),
                cornerRadius = CornerRadius(9f)
            )
            drawRoundRect(
                color = edge, topLeft = Offset(1f, 1f), size = Size(98f, 74f),
                cornerRadius = CornerRadius(9f), style = Stroke(1.5f)
            )
            drawRoundRect(
                color = light.copy(alpha = .65f), topLeft = Offset(3f, 3f),
                size = Size(94f, 70f), cornerRadius = CornerRadius(7f),
                style = Stroke(.6f)
            )
            val contacts = Path().apply {
                moveTo(33f, 1f)
                lineTo(33f, 12f)
                lineTo(40f, 22f)
                lineTo(60f, 22f)
                lineTo(67f, 12f)
                lineTo(67f, 1f)

                moveTo(40f, 22f)
                lineTo(33f, 31f)
                lineTo(33f, 45f)
                lineTo(40f, 54f)
                lineTo(60f, 54f)
                lineTo(67f, 45f)
                lineTo(67f, 31f)
                lineTo(60f, 22f)

                moveTo(40f, 54f)
                lineTo(33f, 64f)
                lineTo(33f, 75f)
                moveTo(60f, 54f)
                lineTo(67f, 64f)
                lineTo(67f, 75f)

                moveTo(1f, 25f)
                lineTo(37f, 25f)
                moveTo(1f, 51f)
                lineTo(37f, 51f)
                moveTo(63f, 25f)
                lineTo(99f, 25f)
                moveTo(63f, 51f)
                lineTo(99f, 51f)
            }
            val groove = Stroke(1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            withTransform({ translate(.4f, .65f) }) {
                drawPath(contacts, light.copy(alpha = .8f), style = groove)
            }
            drawPath(contacts, edge.copy(alpha = .9f), style = groove)
        }
    }
}

@Preview(name = "Gold and silver card chips", widthDp = 190, heightDp = 80, showBackground = true)
@Composable
private fun WalletCardChipPreview() {
    Row(
        Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WalletCardChip(gold = true, modifier = Modifier.size(66.dp, 50.dp))
        WalletCardChip(gold = false, modifier = Modifier.size(66.dp, 50.dp))
    }
}
