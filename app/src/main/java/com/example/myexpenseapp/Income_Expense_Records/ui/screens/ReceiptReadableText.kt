package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr

private val readableNumericValue = Regex("""^(?:(?:[A-Z]{2,3}[$]?|[$€£¥])[ ]*)?[-+]?[0-9][0-9.,/:% -]*(?:[ ]*[a-zA-Zµμ°%]+)?$""")

/** Show recognised receipt text in a readable layout. */
@Composable
internal fun ReceiptReadableText(document: ReadableScanDocument, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color.White, contentColor = Color(0xFF202124),
        shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFFE2E4E8))) {
        SelectionContainer {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (document.reviewCount > 0) item {
                    Text(tr("Marked text needs checking against the full receipt.", "标记文字请与完整收据核对。"),
                        style = MaterialTheme.typography.bodySmall, color = Color(0xFF775411), modifier = Modifier.padding(bottom = 8.dp))
                }
                itemsIndexed(document.rows) { index, row ->
                    Row(Modifier.fillMaxWidth().padding(top = if (row.heading && index > 0) 8.dp else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Text(if (row.needsReview) "•" else "", Modifier.widthIn(min = 6.dp, max = 6.dp),
                            color = Color(0xFF996800), style = MaterialTheme.typography.bodySmall)
                        ReadableTextRow(row, Modifier.weight(1f).padding(vertical = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadableTextRow(row: ReadableScanRow, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = if (row.heading) 18.sp else 15.sp,
        lineHeight = if (row.heading) 26.sp else 22.sp, fontWeight = if (row.heading) FontWeight.SemiBold else FontWeight.Normal)
    val cells = row.cells
    if (cells.size == 1 || row.paragraph) {
        Text(cells.joinToString(" ") { it.text }, modifier, style = style)
    } else if (cells.size == 2 && readableNumericValue.matches(cells.last().text)) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Text(cells.first().text, Modifier.weight(1f), style = style)
            Text(cells.last().text, Modifier.widthIn(max = 112.dp), style = style.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            cells.forEachIndexed { index, cell ->
                val next = cells.getOrNull(index + 1)?.left ?: 1f
                val width = (next - cell.left).coerceAtLeast(.12f)
                Text(cell.text, Modifier.weight(width), style = style,
                    textAlign = if (index == cells.lastIndex || readableNumericValue.matches(cell.text)) TextAlign.End else TextAlign.Start)
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 720)
@Composable
private fun ReceiptReadableTextPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme(darkTheme = true) {
        ReceiptReadableText(ReadableScanDocument(listOf(
            ReadableScanRow(listOf(ReadableScanCell("DEMO SHOP", 0f)), false, heading = true),
            ReadableScanRow(listOf(ReadableScanCell("25/03/2025 19:22", 0f)), false),
            ReadableScanRow(listOf(ReadableScanCell("Item", 0f), ReadableScanCell("Amount", .78f)), false),
            ReadableScanRow(listOf(ReadableScanCell("Fresh milk and wholemeal bread", 0f), ReadableScanCell("12.50", .78f)), false),
            ReadableScanRow(listOf(ReadableScanCell("Total", 0f), ReadableScanCell("12.50", .78f)), false),
            ReadableScanRow(listOf(ReadableScanCell("Expansive 16:10 3-sided NanoEdge display", 0f)), false, paragraph = true),
            ReadableScanRow(listOf(ReadableScanCell("FHD IR camera allows face login", 0f)), false, paragraph = true),
            ReadableScanRow(listOf(ReadableScanCell("ASUS AI noise-canceling for clear video calls", 0f)), true, paragraph = true)
        )), Modifier.fillMaxSize().padding(12.dp))
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 320, heightDp = 800)
@Composable
private fun ReceiptInvoiceTextPreview() {
    val pieces = listOf(
        ScanTextPiece("INVOICE", 180.0, 40.0, 280.0, 40.0),
        ScanTextPiece("Invoice #: INV-DEMO-123", 220.0, 110.0, 360.0, 24.0),
        ScanTextPiece("Date: 2026-11-18", 180.0, 150.0, 280.0, 24.0),
        ScanTextPiece("Payment: PayPal Developer Portal", 260.0, 190.0, 440.0, 24.0),
        ScanTextPiece("Bill To:", 100.0, 250.0, 120.0, 24.0),
        ScanTextPiece("member", 100.0, 290.0, 120.0, 24.0),
        ScanTextPiece("Phone: 011-1234 5678", 200.0, 330.0, 320.0, 24.0),
        ScanTextPiece("Email: member@example.com", 260.0, 370.0, 440.0, 24.0),
        ScanTextPiece("Order Items:", 150.0, 440.0, 220.0, 24.0),
        ScanTextPiece("crystal Lamps (Qty:", 190.0, 490.0, 300.0, 24.0),
        ScanTextPiece("1)", 52.0, 524.0, 24.0, 24.0, confidence = .65f),
        ScanTextPiece("RM 199.00", 540.0, 524.0, 130.0, 24.0),
        ScanTextPiece("Delivery Fee:", 150.0, 590.0, 220.0, 24.0),
        ScanTextPiece("RM 50.00", 540.0, 590.0, 130.0, 24.0),
        ScanTextPiece("Total Amount:", 150.0, 640.0, 220.0, 24.0),
        ScanTextPiece("RM 249.00", 540.0, 640.0, 130.0, 24.0)
    )
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        ReceiptReadableText(readableScanDocument(pieces), Modifier.fillMaxSize().padding(12.dp))
    }
}

