package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculator
import com.example.model.DashboardStats
import com.example.model.DateFilterOption
import com.example.model.Trade
import com.example.model.UiState
import com.example.ui.components.AssetPerformanceChart
import com.example.ui.components.CumulativeEquityCurveChart
import com.example.ui.components.DailyPnlBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldEdgeBrandHeader
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.MonthlyPerformanceChart
import com.example.ui.components.WinLossPieChart
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LightGrey
import com.example.ui.theme.LossRed
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.ReportUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    tradesState: UiState<List<Trade>>,
    stats: DashboardStats,
    allTimeStats: DashboardStats,
    dateFilter: DateFilterOption,
    customRange: Pair<Long?, Long?>,
    reportState: ReportUiState,
    userEmail: String?,
    onSelectDateFilter: (DateFilterOption) -> Unit,
    onSelectCustomRange: (Long, Long) -> Unit,
    onAddTradeClick: () -> Unit,
    onOpenReportsClick: () -> Unit,
    onDismissAutoReportBanner: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GoldEdgeBrandHeader(
                    subtitle = userEmail ?: stringResource(R.string.brand_subtitle),
                    trailingContent = {
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = stringResource(R.string.cd_sign_out),
                                tint = BrightGold
                            )
                        }
                    }
                )
            }

            // Auto-prepared previous-month PDF report reminder
            if (!reportState.autoReportBannerText.isNullOrBlank()) {
                item {
                    Surface(
                        color = GoldContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Monthly Report Ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrightGold
                                )
                                Text(
                                    text = reportState.autoReportBannerText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                            }
                            TextButton(onClick = onOpenReportsClick) {
                                Text("View", color = BrightGold, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onDismissAutoReportBanner) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = LightGrey,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Date Filter Row: Today, This Week, This Month, Custom, All Time
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFilterOption.entries.forEach { option ->
                        val selected = dateFilter == option
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (option == DateFilterOption.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    onSelectDateFilter(option)
                                }
                            },
                            label = {
                                val labelText = if (option == DateFilterOption.CUSTOM &&
                                    selected && customRange.first != null && customRange.second != null
                                ) {
                                    val fmt = SimpleDateFormat("MMM d", Locale.US)
                                    "${fmt.format(Date(customRange.first!!))} – ${fmt.format(Date(customRange.second!!))}"
                                } else {
                                    option.label
                                }
                                Text(labelText)
                            },
                            leadingIcon = if (option == DateFilterOption.CUSTOM) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DeepNavy,
                                labelColor = LightGrey,
                                selectedContainerColor = GoldContainer,
                                selectedLabelColor = BrightGold,
                                selectedLeadingIconColor = BrightGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder,
                                selectedBorderColor = MetallicGold
                            ),
                            modifier = Modifier.testTag("dashboard_filter_${option.name.lowercase()}")
                        )
                    }
                }
            }

            when (tradesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MetallicGold)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = LossRed.copy(alpha = 0.6f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = LossRed)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = tradesState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LossRed
                                )
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    // Hero Net P/L Card
                    item {
                        NetPnlHeroCard(
                            stats = stats,
                            periodLabel = dateFilter.label
                        )
                    }

                    if (tradesState.data.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.ShowChart,
                                title = "Your Trading Vault Is Ready",
                                subtitle = "Log your first Gold, Silver, Forex, Indices, or Crypto trade to unlock live KPIs, equity curves, and monthly PDF reports.",
                                actionLabel = "Log First Trade",
                                onActionClick = onAddTradeClick
                            )
                        }
                    } else {
                        // Core KPI Grid (All 11 required Dashboard Metrics)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KpiMetricTile(
                                        label = "Total Trades",
                                        value = "${stats.totalTrades}",
                                        subtitle = "${stats.breakevenTrades} breakeven",
                                        icon = Icons.Default.Assessment,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricTile(
                                        label = "Win Rate",
                                        value = "${TradeCalculator.formatNumber(stats.winRate, 1)}%",
                                        valueColor = if (stats.winRate >= 50.0) ProfitGreen else BrightGold,
                                        subtitle = "${stats.winningTrades}W / ${stats.losingTrades}L",
                                        icon = Icons.Default.EmojiEvents,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KpiMetricTile(
                                        label = "Winning Trades",
                                        value = "${stats.winningTrades}",
                                        valueColor = ProfitGreen,
                                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                                        iconTint = ProfitGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricTile(
                                        label = "Losing Trades",
                                        value = "${stats.losingTrades}",
                                        valueColor = LossRed,
                                        icon = Icons.AutoMirrored.Filled.TrendingDown,
                                        iconTint = LossRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KpiMetricTile(
                                        label = "Total Profit",
                                        value = TradeCalculator.formatSignedMoney(stats.totalGrossProfit),
                                        valueColor = ProfitGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricTile(
                                        label = "Total Loss",
                                        value = TradeCalculator.formatSignedMoney(-stats.totalGrossLoss),
                                        valueColor = LossRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KpiMetricTile(
                                        label = "Avg Risk-Reward",
                                        value = TradeCalculator.formatRiskReward(stats.averageRiskReward),
                                        valueColor = BrightGold,
                                        icon = Icons.Default.Balance,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KpiMetricTile(
                                        label = "Avg Duration",
                                        value = TradeCalculator.formatDuration(stats.averageDurationMinutes.toLong()),
                                        icon = Icons.Default.Schedule,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val best = stats.bestTrade
                                    KpiMetricTile(
                                        label = "Best Trade",
                                        value = best?.let {
                                            TradeCalculator.formatSignedMoney(
                                                it.grossProfitLoss,
                                                it.quoteCurrency,
                                                it.monetaryPnlAvailable
                                            )
                                        } ?: "—",
                                        valueColor = ProfitGreen,
                                        subtitle = best?.let { "${it.assetSymbol} • ${it.direction}" },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val worst = stats.worstTrade
                                    KpiMetricTile(
                                        label = "Worst Trade",
                                        value = worst?.let {
                                            TradeCalculator.formatSignedMoney(
                                                it.grossProfitLoss,
                                                it.quoteCurrency,
                                                it.monetaryPnlAvailable
                                            )
                                        } ?: "—",
                                        valueColor = LossRed,
                                        subtitle = worst?.let { "${it.assetSymbol} • ${it.direction}" },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // 1. Cumulative Equity Curve
                        item {
                            CumulativeEquityCurveChart(points = stats.equityCurve)
                        }

                        // 2. Daily Profit/Loss Chart
                        item {
                            DailyPnlBarChart(points = stats.dailySeries)
                        }

                        // 3. Win vs Loss Pie Chart
                        item {
                            WinLossPieChart(
                                wins = stats.winningTrades,
                                losses = stats.losingTrades,
                                breakeven = stats.breakevenTrades,
                                winRate = stats.winRate
                            )
                        }

                        // 4. Monthly Performance Chart (uses all-time monthly series for longitudinal clarity)
                        item {
                            MonthlyPerformanceChart(
                                points = if (stats.monthlySeries.size >= 2) stats.monthlySeries else allTimeStats.monthlySeries
                            )
                        }

                        // 5. Asset-wise Performance Chart
                        item {
                            AssetPerformanceChart(assets = stats.assetBreakdown)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis
                        if (s != null && e != null) {
                            onSelectCustomRange(
                                AnalyticsEngine.utcPickerMillisToLocalDay(s),
                                AnalyticsEngine.utcPickerMillisToLocalDay(e)
                            )
                        }
                        showDateRangeDialog = false
                    }
                ) {
                    Text("Apply", color = BrightGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text("Cancel", color = LightGrey)
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                modifier = Modifier.height(460.dp)
            )
        }
    }
}

@Composable
private fun NetPnlHeroCard(
    stats: DashboardStats,
    periodLabel: String
) {
    val netColor = when {
        stats.netProfitLoss > 0.004 -> ProfitGreen
        stats.netProfitLoss < -0.004 -> LossRed
        else -> CrispWhite
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = MetallicGold.copy(alpha = 0.55f),
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NET PROFIT / LOSS",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                color = BrightGold
            )
            Surface(
                color = ElevatedNavy,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = periodLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LightGrey,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = TradeCalculator.formatSignedMoney(stats.netProfitLoss),
            style = MonoLargeStyle.copy(fontSize = 32.sp),
            color = netColor,
            modifier = Modifier.testTag("dashboard_net_pnl")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Gross Profit: ${TradeCalculator.formatSignedMoney(stats.totalGrossProfit)}",
                style = MonoSmallStyle,
                color = ProfitGreen
            )
            Text(
                text = "Gross Loss: ${TradeCalculator.formatSignedMoney(-stats.totalGrossLoss)}",
                style = MonoSmallStyle,
                color = LossRed
            )
        }
        if (stats.hasNonUsdTrades) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "USD aggregate excludes cross-currency or price-movement-only entries.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
    }
}
