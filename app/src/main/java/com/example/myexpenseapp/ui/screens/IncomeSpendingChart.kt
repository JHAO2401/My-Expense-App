package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import java.text.SimpleDateFormat
import java.util.Locale

internal data class FinanceTrendPoint(val time: Long, val income: Double, val spending: Double)

/** Keep every event, even in the same hour, so income and expense segments never cancel each other out. */
internal fun financeTrendPoints(transactions: List<Transaction>): List<FinanceTrendPoint> =
    transactions.sortedWith(compareBy<Transaction> { it.date }.thenBy { it.id }).map { transaction ->
        FinanceTrendPoint(transaction.date,
            if (transaction.type == TransactionType.INCOME) transaction.amount else 0.0,
            if (transaction.type == TransactionType.EXPENSE) transaction.amount else 0.0)
    }

internal fun financeTrendBalances(points: List<FinanceTrendPoint>): List<Double> =
    points.runningFold(0.0) { balance, point -> balance + point.income - point.spending }

@Composable
internal fun IncomeSpendingChart(
    points: List<FinanceTrendPoint>,
    period: Int,
    selectedIndex: Int,
    onPointSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = selectedIndex.takeIf { it in points.indices } ?: points.lastIndex
    val selectedPoint = points.getOrNull(selected)
    val balances = remember(points) { financeTrendBalances(points) }
    val income = MaterialTheme.colorScheme.tertiary
    val spending = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val textStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = ink)
    val measurer = rememberTextMeasurer()
    val dateFormat = remember(period, AppSettings.currentLanguage) {
        SimpleDateFormat(if (period < 2) "HH:mm" else if (period == 4) "MMM" else "d MMM",
            if (AppSettings.currentLanguage == "zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
    }
    val dateLabel = selectedPoint?.let { dateFormat.format(java.util.Date(it.time)) }
    val incomeValue = if (selectedIndex in points.indices) selectedPoint?.income ?: 0.0 else points.sumOf { it.income }
    val spendingValue = if (selectedIndex in points.indices) selectedPoint?.spending ?: 0.0 else points.sumOf { it.spending }
    val summary = if (selectedPoint == null) tr("No transactions in this period", "此时段暂无记录")
        else dateLabel + " · " + tr("Income", "收入") + " " + AppSettings.formatAmount(incomeValue) +
            " · " + tr("Spending", "支出") + " " + AppSettings.formatAmount(spendingValue)
    Column(modifier.semantics { contentDescription = summary }.testTag("income-spending-chart"),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Income", "收入"), style = MaterialTheme.typography.labelSmall, color = ink)
                Text("+" + AppSettings.formatAmount(incomeValue), color = income, style = MaterialTheme.typography.titleSmall)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(tr("Spending", "支出"), style = MaterialTheme.typography.labelSmall, color = ink)
                Text("−" + AppSettings.formatAmount(spendingValue), color = spending, style = MaterialTheme.typography.titleSmall)
            }
        }
        Text(tr("Cumulative cash flow", "累计收支变化"), style = MaterialTheme.typography.labelSmall, color = ink)
        if (points.isEmpty()) {
            Text(summary, Modifier.padding(vertical = 64.dp), style = MaterialTheme.typography.bodySmall, color = ink)
        } else Canvas(Modifier.fillMaxWidth().height(if (points.size <= 3) 180.dp else 216.dp).testTag("income-spending-plot")
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val left = 44.dp.toPx()
                    val plotWidth = (size.width - left - 8.dp.toPx()).coerceAtLeast(1f)
                    val step = minOf(plotWidth / points.size, 56.dp.toPx())
                    val start = left + (plotWidth - step * points.size) / 2
                    onPointSelected((kotlin.math.round((tap.x - start) / step).toInt() - 1).coerceIn(points.indices))
                }
            }) {
            val left = 44.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 24.dp.toPx()
            val bottom = size.height - 24.dp.toPx()
            val minimum = minOf(0.0, balances.minOrNull() ?: 0.0)
            val maximum = maxOf(0.0, balances.maxOrNull() ?: 0.0)
            val range = (maximum - minimum).coerceAtLeast(1.0)
            val step = minOf((right - left) / points.size, 56.dp.toPx())
            val startX = left + (right - left - step * points.size) / 2
            fun x(index: Int) = startX + step * (index + 1)
            fun y(value: Double) = bottom - ((value - minimum) / range).toFloat() * (bottom - top)
            val zero = y(0.0)
            fun axis(value: Double): String {
                val magnitude = kotlin.math.abs(value)
                val number = if (magnitude >= 1000) String.format(Locale.ENGLISH, "%.1fk", magnitude / 1000)
                    .replace(".0k", "k") else String.format(Locale.ENGLISH, "%.0f", magnitude)
                return (if (value < 0) "−" else if (value > 0) "+" else "") + number
            }
            repeat(5) { index ->
                val value = minimum + range * index / 4
                val yy = y(value)
                drawLine(grid.copy(alpha = .55f), Offset(left, yy), Offset(right, yy), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
                val label = measurer.measure(axis(value), textStyle)
                drawText(label, topLeft = Offset(0f, yy - label.size.height / 2f))
            }
            drawLine(grid, Offset(left, zero), Offset(right, zero), 1.dp.toPx())
            val barWidth = (step * .4f).coerceIn(2.dp.toPx(), 18.dp.toPx())
            val coordinates = balances.mapIndexed { index, value ->
                Offset(if (index == 0) startX else x(index - 1), y(value))
            }
            points.forEachIndexed { index, point ->
                val color = if (point.spending > point.income) spending else income
                val end = coordinates[index + 1]
                val start = coordinates[index]
                drawRoundRect(if (index == selected) color.copy(alpha = .4f) else grid.copy(alpha = .5f),
                    topLeft = Offset(end.x - barWidth / 2, minOf(end.y, zero)),
                    size = Size(barWidth, kotlin.math.abs(end.y - zero)), cornerRadius = CornerRadius(barWidth / 2))
                val segment = Path().apply {
                    moveTo(start.x, start.y)
                    val middle = (start.x + end.x) / 2
                    cubicTo(middle, start.y, middle, end.y, end.x, end.y)
                }
                drawPath(segment, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                if (points.size <= 32 || index == selected) {
                    drawCircle(color, if (index == selected) 4.dp.toPx() else 2.dp.toPx(), end)
                    if (index == selected) drawCircle(surface, 2.dp.toPx(), end)
                }
            }
            val selectedX = x(selected)
            val selectedY = coordinates[selected + 1].y
            drawLine(ink.copy(alpha = .4f), Offset(selectedX, top), Offset(selectedX, bottom), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            val chosen = points[selected]
            val isIncome = chosen.income >= chosen.spending
            val amount = if (isIncome) chosen.income else chosen.spending
            val color = if (isIncome) income else spending
            val bubble = measurer.measure((if (isIncome) "+" else "−") + AppSettings.formatAmount(amount),
                textStyle.copy(color = surface, fontSize = 11.sp))
            val bubbleWidth = bubble.size.width + 16.dp.toPx()
            val bubbleHeight = bubble.size.height + 8.dp.toPx()
            val bubbleX = (selectedX - bubbleWidth / 2).coerceIn(left, (right - bubbleWidth).coerceAtLeast(left))
            val aboveY = selectedY - bubbleHeight - 4.dp.toPx()
            val bubbleY = if (aboveY >= 0f) aboveY else selectedY + 6.dp.toPx()
            drawRoundRect(color, Offset(bubbleX, bubbleY), Size(bubbleWidth, bubbleHeight), CornerRadius(8.dp.toPx()))
            drawText(bubble, topLeft = Offset(bubbleX + 8.dp.toPx(), bubbleY + 4.dp.toPx()))
            val labelIndices = if (points.size <= 5) points.indices.toList()
                else listOf(0, points.lastIndex / 2, points.lastIndex)
            (listOf(selected) + labelIndices).distinct()
                .distinctBy { dateFormat.format(java.util.Date(points[it].time)) }.sorted().forEach { index ->
                if (index == selected || kotlin.math.abs(x(index) - selectedX) > 40.dp.toPx()) {
                    val label = measurer.measure(dateFormat.format(java.util.Date(points[index].time)), textStyle)
                    drawText(label, topLeft = Offset((x(index) - label.size.width / 2f).coerceIn(left, right - label.size.width),
                        size.height - label.size.height))
                }
            }
        }
    }
}
