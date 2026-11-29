package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.TradeCalculator
import com.example.model.DashboardStats
import com.example.ui.components.AssetPerformanceChart
import com.example.ui.components.CategoryComparisonChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DividerNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ProfitGreen

@Composable
fun AnalyticsScreen(
    stats: DashboardStats,
    onAddTradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Analytics & Performance",
                    subtitle = "Deep statistical edge across Gold, Silver, Forex, Indices & Crypto"
                )
            }

            if (stats.totalTrades == 0) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Analytics,
                        title = "No Analytics Data Yet",
                        subtitle = "Log trades across Gold, Silver, Forex, and Crypto to compare win rates, R:R ratios, and asset profitability.",
                        actionLabel = "Add New Trade",
                        onActionClick = onAddTradeClick
                    )
                }
            } else {
                // All 10 dedicated Analytics metrics
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricTile(
                                label = "Overall Win Rate",
                                value = "${TradeCalculator.formatNumber(stats.winRate, 1)}%",
                                valueColor = if (stats.winRate >= 50.0) ProfitGreen else BrightGold,
                                subtitle = "${stats.winningTrades}W • ${stats.losingTrades}L • ${stats.breakevenTrades}BE",
                                icon = Icons.Default.EmojiEvents,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricTile(
                                label = "Avg Risk-Reward",
                                value = TradeCalculator.formatRiskReward(stats.averageRiskReward),
                                valueColor = BrightGold,
                                subtitle = "${stats.totalTrades} total trades",
                                icon = Icons.Default.Balance,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricTile(
                                label = "Avg Winning Trade",
                                value = TradeCalculator.formatSignedMoney(stats.averageWinningTrade),
                                valueColor = ProfitGreen,
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                iconTint = ProfitGreen,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricTile(
                                label = "Avg Losing Trade",
                                value = TradeCalculator.formatSignedMoney(-stats.averageLosingTrade),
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
                                label = "Largest Win",
                                value = TradeCalculator.formatSignedMoney(stats.largestWinningTrade),
                                valueColor = ProfitGreen,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricTile(
                                label = "Largest Loss",
                                value = TradeCalculator.formatSignedMoney(-stats.largestLosingTrade),
                                valueColor = LossRed,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricTile(
                                label = "Total Trading Days",
                                value = "${stats.totalTradingDays}",
                                subtitle = "Active days logged",
                                icon = Icons.Default.CalendarMonth,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricTile(
                                label = "Avg Trade Duration",
                                value = TradeCalculator.formatDuration(stats.averageDurationMinutes.toLong()),
                                subtitle = "Time in market",
                                icon = Icons.Default.Schedule,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val top = stats.mostProfitableAsset
                            KpiMetricTile(
                                label = "Most Profitable Asset",
                                value = top?.symbol ?: "—",
                                valueColor = BrightGold,
                                subtitle = top?.let {
                                    TradeCalculator.formatSignedMoney(it.netPnl, it.quoteCurrency, it.monetaryAvailable)
                                },
                                icon = Icons.Default.Star,
                                modifier = Modifier.weight(1f)
                            )
                            val bottom = stats.leastProfitableAsset
                            KpiMetricTile(
                                label = "Least Profitable Asset",
                                value = bottom?.symbol ?: "—",
                                valueColor = if ((bottom?.netPnl ?: 0.0) < 0.0) LossRed else CrispWhite,
                                subtitle = bottom?.let {
                                    TradeCalculator.formatSignedMoney(it.netPnl, it.quoteCurrency, it.monetaryAvailable)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Multi-Asset Class Comparison (Gold vs Silver vs Forex vs Indices vs Crypto)
                item {
                    CategoryComparisonChart(categories = stats.categoryComparison)
                }

                // Detailed Asset-Class Matrix Table
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        SectionHeader(
                            title = "Asset Class Scorecard",
                            subtitle = "Win rate, trade count, average R:R, and net USD P/L"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("CLASS", style = MaterialTheme.typography.labelSmall, color = BrightGold, modifier = Modifier.weight(1.2f))
                            Text("TRADES", style = MaterialTheme.typography.labelSmall, color = BrightGold, modifier = Modifier.weight(0.8f))
                            Text("WIN %", style = MaterialTheme.typography.labelSmall, color = BrightGold, modifier = Modifier.weight(0.9f))
                            Text("AVG R:R", style = MaterialTheme.typography.labelSmall, color = BrightGold, modifier = Modifier.weight(0.9f))
                            Text("NET P/L", style = MaterialTheme.typography.labelSmall, color = BrightGold, modifier = Modifier.weight(1.2f))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = DividerNavy)
                        stats.categoryComparison.forEach { cat ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat.groupLabel, style = MaterialTheme.typography.bodyMedium, color = CrispWhite, modifier = Modifier.weight(1.2f))
                                Text("${cat.tradeCount}", style = MonoSmallStyle, color = MutedSlate, modifier = Modifier.weight(0.8f))
                                Text(
                                    if (cat.tradeCount == 0) "—" else "${TradeCalculator.formatNumber(cat.winRate, 0)}%",
                                    style = MonoSmallStyle,
                                    color = CrispWhite,
                                    modifier = Modifier.weight(0.9f)
                                )
                                Text(
                                    if (cat.tradeCount == 0) "—" else TradeCalculator.formatRiskReward(cat.averageRr),
                                    style = MonoSmallStyle,
                                    color = BrightGold,
                                    modifier = Modifier.weight(0.9f)
                                )
                                Text(
                                    if (cat.tradeCount == 0) "—" else TradeCalculator.formatSignedMoney(cat.netPnl),
                                    style = MonoSmallStyle,
                                    color = when {
                                        cat.tradeCount == 0 -> MutedSlate
                                        cat.netPnl >= 0.0 -> ProfitGreen
                                        else -> LossRed
                                    },
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                        }
                    }
                }

                // Symbol-by-symbol breakdown
                item {
                    AssetPerformanceChart(assets = stats.assetBreakdown)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
