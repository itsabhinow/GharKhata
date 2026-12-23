package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.ui.CategorySlice
import com.example.ui.MonthlyPoint
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.financialColors

@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyPoint>,
    incomeLabel: String,
    expenseLabel: String,
    modifier: Modifier = Modifier,
) {
    val incomeColor = MaterialTheme.financialColors.income
    val expenseColor = MaterialTheme.financialColors.expense
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = (points.maxOfOrNull { maxOf(it.income, it.expense) } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 12.dp),
        ) {
            LegendDot(incomeColor, incomeLabel)
            LegendDot(expenseColor, expenseLabel)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val h = size.height
            val w = size.width
            // Horizontal guide lines
            repeat(3) { i ->
                val y = h * (i / 3f) + 8f
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            if (points.isEmpty()) return@Canvas
            val groupW = w / points.size
            val barW = (groupW * 0.28f).coerceAtMost(24.dp.toPx())
            val gap = 4.dp.toPx()
            points.forEachIndexed { idx, p ->
                val centerX = groupW * idx + groupW / 2f
                val incH = ((p.income / maxVal) * (h - 16f)).toFloat().coerceAtLeast(if (p.income > 0) 6f else 0f)
                val expH = ((p.expense / maxVal) * (h - 16f)).toFloat().coerceAtLeast(if (p.expense > 0) 6f else 0f)
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX - barW - gap / 2f, h - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX + gap / 2f, h - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    slices: List<CategorySlice>,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.amount }.coerceAtLeast(0.01)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val topSlices = slices.take(6)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 22.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                if (slices.isEmpty()) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                } else {
                    var startAngle = -90f
                    topSlices.forEachIndexed { idx, s ->
                        val sweep = ((s.amount / total) * 360.0).toFloat()
                        val col = Formatters.parseColor(s.colorHex, ChartPalette[idx % ChartPalette.size])
                        drawArc(
                            color = col,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Formatters.compactInr(if (slices.isEmpty()) 0.0 else slices.sumOf { it.amount }),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            topSlices.take(5).forEachIndexed { idx, s ->
                val col = Formatters.parseColor(s.colorHex, ChartPalette[idx % ChartPalette.size])
                val pct = ((s.amount / total) * 100).toInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(col))
                    Text(
                        text = s.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun DailySpendingAreaChart(
    points: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTop = lineColor.copy(alpha = 0.28f)
    val fillBottom = lineColor.copy(alpha = 0.02f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = (points.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val w = size.width
            val h = size.height
            drawLine(gridColor, Offset(0f, h - 1f), Offset(w, h - 1f), 1.dp.toPx())
            drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), 1.dp.toPx())
            if (points.size < 2) return@Canvas
            val stepX = w / (points.size - 1)
            val coords = points.mapIndexed { idx, p ->
                val x = idx * stepX
                val y = h - ((p.second / maxVal) * (h - 20f)).toFloat() - 8f
                Offset(x, y)
            }
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val cx = (prev.x + curr.x) / 2f
                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h)
                lineTo(coords.first().x, h)
                close()
            }
            drawPath(fillPath, brush = Brush.verticalGradient(listOf(fillTop, fillBottom)))
            drawPath(linePath, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 3.dp.toPx(), center = pt)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (points.isNotEmpty()) {
                Text(points.first().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points[points.size / 2].first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points.last().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun MonthlySavingsBarChart(
    points: List<MonthlyPoint>,
    modifier: Modifier = Modifier,
) {
    val posColor = MaterialTheme.financialColors.income
    val negColor = MaterialTheme.financialColors.expense
    val maxAbs = (points.maxOfOrNull { kotlin.math.abs(it.savings) } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val midY = size.height / 2f
            drawLine(negColor.copy(alpha = 0.25f), Offset(0f, midY), Offset(size.width, midY), 1.dp.toPx())
            if (points.isEmpty()) return@Canvas
            val groupW = size.width / points.size
            val barW = (groupW * 0.45f).coerceAtMost(28.dp.toPx())
            points.forEachIndexed { i, pt ->
                val x = groupW * i + (groupW - barW) / 2f
                val barH = ((kotlin.math.abs(pt.savings) / maxAbs) * (midY - 8f)).toFloat().coerceAtLeast(4f)
                val top = if (pt.savings >= 0) midY - barH else midY
                drawRoundRect(
                    color = if (pt.savings >= 0) posColor else negColor,
                    topLeft = Offset(x, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun BudgetProgressBar(
    ratio: Float,
    modifier: Modifier = Modifier,
) {
    val fin = MaterialTheme.financialColors
    val barColor = when {
        ratio >= 1f -> fin.expense
        ratio >= 0.9f -> Color(0xFFEA580C)
        ratio >= 0.75f -> fin.warning
        else -> fin.income
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(99.dp))
                .background(barColor)
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
