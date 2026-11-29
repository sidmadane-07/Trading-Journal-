package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.TradeCalculator
import com.example.model.AssetPerformance
import com.example.model.CategoryPerformance
import com.example.model.DailyPnlPoint
import com.example.model.EquityPoint
import com.example.model.MonthlyPnlPoint
import com.example.ui.theme.BreakevenSlate
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CryptoAssetColor
import com.example.ui.theme.DividerNavy
import com.example.ui.theme.ForexAssetColor
import com.example.ui.theme.GoldAssetColor
import com.example.ui.theme.IndicesAssetColor
import com.example.ui.theme.LightGrey
import com.example.ui.theme.LossRed
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SilverAssetColor
import kotlin.math.abs

@Composable
fun CumulativeEquityCurveChart(
    points: List<EquityPoint>,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Cumulative Equity Curve",
                subtitle = "Tap curve to inspect trade progression",
                modifier = Modifier.weight(1f)
            )
            if (points.isNotEmpty()) {
                val active = points[selectedIdx.coerceIn(points.indices)]
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = TradeCalculator.formatSignedMoney(active.cumulativePnl),
                        style = MonoSmallStyle,
                        color = if (active.cumulativePnl >= 0.0) ProfitGreen else LossRed
                    )
                    Text(
                        text = active.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (points.isEmpty()) {
            ChartEmptyPlaceholder("Add trades to plot your cumulative equity curve.")
            return@GlassCard
        }

        val minVal = minOf(0.0, points.minOf { it.cumulativePnl })
        val maxVal = maxOf(0.0, points.maxOf { it.cumulativePnl })
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size > 1) {
                            val step = size.width.toFloat() / (points.size - 1)
                            selectedIdx = ((offset.x / step).toInt()).coerceIn(0, points.lastIndex)
                        } else {
                            selectedIdx = 0
                        }
                    }
                }
        ) {
            val padTop = 14f
            val padBottom = 14f
            val usableH = size.height - padTop - padBottom

            fun yFor(value: Double): Float =
                padTop + ((maxVal - value) / range).toFloat() * usableH

            val zeroY = yFor(0.0)
            // Horizontal grid & zero baseline
            drawLine(
                color = DividerNavy,
                start = Offset(0f, padTop),
                end = Offset(size.width, padTop),
                strokeWidth = 1f
            )
            drawLine(
                color = MetallicGold.copy(alpha = 0.4f),
                start = Offset(0f, zeroY),
                end = Offset(size.width, zeroY),
                strokeWidth = 1.5f
            )
            drawLine(
                color = DividerNavy,
                start = Offset(0f, size.height - padBottom),
                end = Offset(size.width, size.height - padBottom),
                strokeWidth = 1f
            )

            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) size.width / 2f else (idx.toFloat() / (points.size - 1)) * size.width
                Offset(x, yFor(pt.cumulativePnl))
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, zeroY)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, zeroY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(MetallicGold.copy(alpha = 0.35f), Color.Transparent)
                    )
                )

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = BrightGold,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            val activeCoord = coords[selectedIdx.coerceIn(coords.indices)]
            drawLine(
                color = MetallicGold.copy(alpha = 0.5f),
                start = Offset(activeCoord.x, padTop),
                end = Offset(activeCoord.x, size.height - padBottom),
                strokeWidth = 1.5f
            )
            drawCircle(
                color = BrightGold.copy(alpha = 0.25f),
                radius = 12f,
                center = activeCoord
            )
            drawCircle(
                color = BrightGold,
                radius = 6f,
                center = activeCoord
            )
        }
    }
}

@Composable
fun DailyPnlBarChart(
    points: List<DailyPnlPoint>,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        val visible = points.takeLast(12)
        var selectedIdx by remember(visible) { mutableIntStateOf(visible.lastIndex.coerceAtLeast(0)) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Daily Profit / Loss",
                subtitle = "Tap any bar to inspect daily result",
                modifier = Modifier.weight(1f)
            )
            if (visible.isNotEmpty()) {
                val active = visible[selectedIdx.coerceIn(visible.indices)]
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = TradeCalculator.formatSignedMoney(active.netPnl),
                        style = MonoSmallStyle,
                        color = if (active.netPnl >= 0.0) ProfitGreen else LossRed
                    )
                    Text(
                        text = "${active.dayLabel} • ${active.tradeCount}T",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (visible.isEmpty()) {
            ChartEmptyPlaceholder("No daily P/L bars in this date range.")
            return@GlassCard
        }

        val maxAbs = visible.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .pointerInput(visible) {
                    detectTapGestures { offset ->
                        val slot = size.width.toFloat() / visible.size
                        selectedIdx = (offset.x / slot).toInt().coerceIn(0, visible.lastIndex)
                    }
                }
        ) {
            val midY = size.height / 2f
            val maxBarH = (size.height / 2f) - 10f
            drawLine(
                color = DividerNavy,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 2f
            )

            val slotW = size.width / visible.size
            val barW = (slotW * 0.56f).coerceIn(8f, 34f)
            visible.forEachIndexed { idx, pt ->
                val centerX = slotW * idx + slotW / 2f
                val h = ((abs(pt.netPnl) / maxAbs) * maxBarH).toFloat().coerceAtLeast(5f)
                val isSelected = idx == selectedIdx
                val baseColor = if (pt.netPnl >= 0.0) ProfitGreen else LossRed
                val drawColor = if (isSelected) baseColor else baseColor.copy(alpha = 0.65f)
                val top = if (pt.netPnl >= 0.0) midY - h else midY
                drawRoundRect(
                    color = drawColor,
                    topLeft = Offset(centerX - barW / 2f, top),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                if (isSelected) {
                    drawRoundRect(
                        color = BrightGold,
                        topLeft = Offset(centerX - barW / 2f, top),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(visible.first().dayLabel, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            if (visible.size > 2) {
                Text(visible[visible.size / 2].dayLabel, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            }
            Text(visible.last().dayLabel, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        }
    }
}

@Composable
fun MonthlyPerformanceChart(
    points: List<MonthlyPnlPoint>,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        val visible = points.takeLast(8)
        var selectedIdx by remember(visible) { mutableIntStateOf(visible.lastIndex.coerceAtLeast(0)) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Monthly Performance",
                subtitle = "Net USD P/L by month",
                modifier = Modifier.weight(1f)
            )
            if (visible.isNotEmpty()) {
                val active = visible[selectedIdx.coerceIn(visible.indices)]
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = TradeCalculator.formatSignedMoney(active.netPnl),
                        style = MonoSmallStyle,
                        color = if (active.netPnl >= 0.0) ProfitGreen else LossRed
                    )
                    Text(
                        text = "${active.monthLabel} (${active.tradeCount}T)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (visible.isEmpty()) {
            ChartEmptyPlaceholder("No monthly performance history yet.")
            return@GlassCard
        }

        val maxAbs = visible.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(visible) {
                    detectTapGestures { offset ->
                        val slot = size.width.toFloat() / visible.size
                        selectedIdx = (offset.x / slot).toInt().coerceIn(0, visible.lastIndex)
                    }
                }
        ) {
            val midY = size.height / 2f
            val maxBarH = (size.height / 2f) - 8f
            drawLine(
                color = DividerNavy,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 2f
            )
            val slotW = size.width / visible.size
            val barW = (slotW * 0.52f).coerceIn(14f, 44f)
            visible.forEachIndexed { idx, pt ->
                val cx = slotW * idx + slotW / 2f
                val h = ((abs(pt.netPnl) / maxAbs) * maxBarH).toFloat().coerceAtLeast(6f)
                val isSelected = idx == selectedIdx
                val fill = if (pt.netPnl >= 0.0) ProfitGreen else LossRed
                val top = if (pt.netPnl >= 0.0) midY - h else midY
                drawRoundRect(
                    color = if (isSelected) fill else fill.copy(alpha = 0.65f),
                    topLeft = Offset(cx - barW / 2f, top),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(7f, 7f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            visible.forEachIndexed { idx, pt ->
                Text(
                    text = pt.monthLabel.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == selectedIdx) BrightGold else MutedSlate
                )
            }
        }
    }
}

@Composable
fun WinLossPieChart(
    wins: Int,
    losses: Int,
    breakeven: Int,
    winRate: Double,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Win vs Loss Ratio",
            subtitle = "Outcome distribution across filtered trades"
        )
        Spacer(modifier = Modifier.height(16.dp))

        val total = wins + losses + breakeven
        if (total == 0) {
            ChartEmptyPlaceholder("Log trades to view win/loss breakdown.")
            return@GlassCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(136.dp)
            ) {
                Canvas(modifier = Modifier.size(136.dp)) {
                    val strokeW = 22.dp.toPx()
                    val inset = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    val topLeft = Offset(inset, inset)

                    val winSweep = (wins.toFloat() / total) * 360f
                    val lossSweep = (losses.toFloat() / total) * 360f
                    val beSweep = (breakeven.toFloat() / total) * 360f

                    var startAngle = -90f
                    if (winSweep > 0f) {
                        drawArc(
                            color = ProfitGreen,
                            startAngle = startAngle,
                            sweepAngle = winSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += winSweep
                    }
                    if (lossSweep > 0f) {
                        drawArc(
                            color = LossRed,
                            startAngle = startAngle,
                            sweepAngle = lossSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += lossSweep
                    }
                    if (beSweep > 0f) {
                        drawArc(
                            color = BreakevenSlate,
                            startAngle = startAngle,
                            sweepAngle = beSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${TradeCalculator.formatNumber(winRate, 1)}%",
                        style = MonoSmallStyle.copy(fontSize = 18.sp),
                        color = BrightGold
                    )
                    Text(
                        text = "WIN RATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendRow(color = ProfitGreen, label = "Wins", count = wins, total = total)
                LegendRow(color = LossRed, label = "Losses", count = losses, total = total)
                LegendRow(color = BreakevenSlate, label = "Breakeven", count = breakeven, total = total)
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, count: Int, total: Int) {
    val pct = if (total > 0) (count * 100.0 / total) else 0.0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = LightGrey)
            Text(
                text = "$count (${TradeCalculator.formatNumber(pct, 0)}%)",
                style = MonoSmallStyle,
                color = CrispWhite
            )
        }
    }
}

@Composable
fun AssetPerformanceChart(
    assets: List<AssetPerformance>,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Asset-Wise Performance",
            subtitle = "Net P/L and win rate by instrument"
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (assets.isEmpty()) {
            ChartEmptyPlaceholder("No instruments traded in this range.")
            return@GlassCard
        }

        val maxAbs = assets.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            assets.take(8).forEach { asset ->
                val barFraction = (abs(asset.netPnl) / maxAbs).toFloat().coerceIn(0.06f, 1f)
                val barColor = when {
                    !asset.monetaryAvailable -> MetallicGold
                    asset.netPnl >= 0.0 -> ProfitGreen
                    else -> LossRed
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = asset.symbol,
                                style = MonoSmallStyle,
                                color = BrightGold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${asset.tradeCount}T • ${TradeCalculator.formatNumber(asset.winRate, 0)}%W",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate
                            )
                        }
                        Text(
                            text = TradeCalculator.formatSignedMoney(
                                amount = asset.netPnl,
                                currency = asset.quoteCurrency,
                                monetaryAvailable = asset.monetaryAvailable
                            ),
                            style = MonoSmallStyle,
                            color = barColor
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(DividerNavy)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryComparisonChart(
    categories: List<CategoryPerformance>,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Gold vs Silver vs Forex vs Indices vs Crypto",
            subtitle = "Multi-asset class comparative performance"
        )
        Spacer(modifier = Modifier.height(14.dp))

        val maxAbs = categories.maxOfOrNull { abs(it.netPnl) }?.coerceAtLeast(1.0) ?: 1.0
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            categories.forEach { cat ->
                val accent = when (cat.groupLabel) {
                    "Gold" -> GoldAssetColor
                    "Silver" -> SilverAssetColor
                    "Forex" -> ForexAssetColor
                    "Indices" -> IndicesAssetColor
                    "Crypto" -> CryptoAssetColor
                    else -> MetallicGold
                }
                val pnlColor = when {
                    cat.tradeCount == 0 -> MutedSlate
                    cat.netPnl >= 0.0 -> ProfitGreen
                    else -> LossRed
                }
                val fraction = if (cat.tradeCount == 0) 0f else (abs(cat.netPnl) / maxAbs).toFloat().coerceIn(0.08f, 1f)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = cat.groupLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = CrispWhite
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${cat.tradeCount}T • ${TradeCalculator.formatNumber(cat.winRate, 0)}%W • ${TradeCalculator.formatRiskReward(cat.averageRr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate
                            )
                        }
                        Text(
                            text = if (cat.tradeCount == 0) "—" else TradeCalculator.formatSignedMoney(cat.netPnl),
                            style = MonoSmallStyle,
                            color = pnlColor
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(DividerNavy)
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (cat.netPnl >= 0.0) accent else LossRed)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartEmptyPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x330A101F))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate
        )
    }
}
