package com.example.domain

import com.example.model.AssetCategory
import com.example.model.AssetPerformance
import com.example.model.CategoryPerformance
import com.example.model.DailyPnlPoint
import com.example.model.DashboardStats
import com.example.model.DateFilterOption
import com.example.model.EquityPoint
import com.example.model.MonthlyPnlPoint
import com.example.model.Trade
import com.example.model.TradeOutcome
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object AnalyticsEngine {

    fun filterByDate(
        trades: List<Trade>,
        option: DateFilterOption,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<Trade> {
        if (option == DateFilterOption.ALL) return trades

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val startMs: Long
        val endMs: Long

        when (option) {
            DateFilterOption.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                startMs = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, 1)
                endMs = cal.timeInMillis - 1L
            }
            DateFilterOption.THIS_WEEK -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                startMs = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, 7)
                endMs = cal.timeInMillis - 1L
            }
            DateFilterOption.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                startMs = cal.timeInMillis
                cal.add(Calendar.MONTH, 1)
                endMs = cal.timeInMillis - 1L
            }
            DateFilterOption.CUSTOM -> {
                if (customStartMs == null || customEndMs == null) return trades
                startMs = startOfDay(minOf(customStartMs, customEndMs))
                endMs = endOfDay(maxOf(customStartMs, customEndMs))
            }
            DateFilterOption.ALL -> return trades
        }

        return trades.filter { it.tradeDateEpochMs in startMs..endMs }
    }

    fun filterByMonth(trades: List<Trade>, year: Int, monthZeroBased: Int): List<Trade> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthZeroBased)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val end = cal.timeInMillis - 1L
        return trades
            .filter { it.tradeDateEpochMs in start..end }
            .sortedBy { it.tradeDateEpochMs }
    }

    fun computeStats(trades: List<Trade>): DashboardStats {
        if (trades.isEmpty()) return DashboardStats()

        val sortedChronological = trades.sortedWith(
            compareBy<Trade> { it.tradeDateEpochMs }
                .thenBy { it.createdAt?.seconds ?: 0L }
        )

        val totalTrades = sortedChronological.size
        val wins = sortedChronological.filter { it.outcomeEnum() == TradeOutcome.PROFIT }
        val losses = sortedChronological.filter { it.outcomeEnum() == TradeOutcome.LOSS }
        val breakevens = sortedChronological.filter { it.outcomeEnum() == TradeOutcome.BREAKEVEN }

        val winRate = (wins.size.toDouble() / totalTrades.toDouble()) * 100.0

        // Monetary aggregations use USD trades (so JPY cross pairs or price-only trades never distort USD sums)
        val usdTrades = sortedChronological.filter {
            it.monetaryPnlAvailable && it.quoteCurrency.equals("USD", ignoreCase = true)
        }
        val hasNonUsdTrades = usdTrades.size < sortedChronological.size

        val totalGrossProfit = usdTrades.filter { it.grossProfitLoss > 0.0 }.sumOf { it.grossProfitLoss }
        val totalGrossLoss = usdTrades.filter { it.grossProfitLoss < 0.0 }.sumOf { abs(it.grossProfitLoss) }
        val netPnl = usdTrades.sumOf { it.grossProfitLoss }

        val validRrs = sortedChronological.map { it.riskRewardRatio }.filter { it.isFinite() && it >= 0.0 }
        val avgRr = if (validRrs.isNotEmpty()) validRrs.average() else 0.0

        val bestTrade = usdTrades.maxByOrNull { it.grossProfitLoss }
            ?: sortedChronological.maxByOrNull { it.priceDifference }
        val worstTrade = usdTrades.minByOrNull { it.grossProfitLoss }
            ?: sortedChronological.minByOrNull { it.priceDifference }

        val avgDuration = sortedChronological.map { it.durationMinutes.toDouble() }.average()

        val winningUsd = usdTrades.filter { it.grossProfitLoss > 0.0 }
        val losingUsd = usdTrades.filter { it.grossProfitLoss < 0.0 }

        val avgWin = if (winningUsd.isNotEmpty()) winningUsd.map { it.grossProfitLoss }.average() else 0.0
        val avgLoss = if (losingUsd.isNotEmpty()) losingUsd.map { abs(it.grossProfitLoss) }.average() else 0.0
        val largestWin = winningUsd.maxOfOrNull { it.grossProfitLoss } ?: 0.0
        val largestLoss = losingUsd.minOfOrNull { it.grossProfitLoss }?.let { abs(it) } ?: 0.0

        val dayFmt = SimpleDateFormat("MMM dd", Locale.US)
        val monthFmt = SimpleDateFormat("MMM yy", Locale.US)

        // Trading days count
        val distinctDays = sortedChronological.map { startOfDay(it.tradeDateEpochMs) }.toSet()

        // Daily P/L series (chronological)
        val dailyGroups = sortedChronological.groupBy { startOfDay(it.tradeDateEpochMs) }
        val dailySeries = dailyGroups.entries
            .sortedBy { it.key }
            .map { (dayStart, dayTrades) ->
                val dayUsdPnl = dayTrades
                    .filter { it.monetaryPnlAvailable && it.quoteCurrency.equals("USD", ignoreCase = true) }
                    .sumOf { it.grossProfitLoss }
                DailyPnlPoint(
                    dayLabel = dayFmt.format(Date(dayStart)),
                    epochDayMs = dayStart,
                    netPnl = dayUsdPnl,
                    tradeCount = dayTrades.size
                )
            }

        // Monthly P/L series (chronological)
        val monthGroups = sortedChronological.groupBy { trade ->
            val c = Calendar.getInstance().apply { timeInMillis = trade.tradeDateEpochMs }
            c.get(Calendar.YEAR) to c.get(Calendar.MONTH)
        }
        val monthlySeries = monthGroups.entries
            .sortedWith(compareBy({ it.key.first }, { it.key.second }))
            .map { (ym, monthTrades) ->
                val c = Calendar.getInstance().apply {
                    set(Calendar.YEAR, ym.first)
                    set(Calendar.MONTH, ym.second)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val mPnl = monthTrades
                    .filter { it.monetaryPnlAvailable && it.quoteCurrency.equals("USD", ignoreCase = true) }
                    .sumOf { it.grossProfitLoss }
                MonthlyPnlPoint(
                    monthLabel = monthFmt.format(c.time),
                    year = ym.first,
                    month = ym.second,
                    netPnl = mPnl,
                    tradeCount = monthTrades.size
                )
            }

        // Cumulative Equity Curve
        var runningEquity = 0.0
        val equityCurve = sortedChronological.mapIndexed { idx, trade ->
            val delta = if (trade.monetaryPnlAvailable && trade.quoteCurrency.equals("USD", ignoreCase = true)) {
                trade.grossProfitLoss
            } else 0.0
            runningEquity += delta
            EquityPoint(
                label = "${dayFmt.format(Date(trade.tradeDateEpochMs))} (${trade.assetSymbol})",
                tradeIndex = idx + 1,
                cumulativePnl = runningEquity,
                tradePnl = delta
            )
        }

        // Asset-wise Performance
        val assetBreakdown = sortedChronological
            .groupBy { it.assetSymbol.uppercase(Locale.US) }
            .map { (symbol, assetTrades) ->
                val assetWins = assetTrades.count { it.outcomeEnum() == TradeOutcome.PROFIT }
                val assetLosses = assetTrades.count { it.outcomeEnum() == TradeOutcome.LOSS }
                val primaryCurrency = assetTrades.firstOrNull()?.quoteCurrency ?: "USD"
                val allMonetary = assetTrades.all { it.monetaryPnlAvailable }
                val assetNet = if (allMonetary) {
                    assetTrades.filter { it.quoteCurrency == primaryCurrency }.sumOf { it.grossProfitLoss }
                } else 0.0
                AssetPerformance(
                    symbol = symbol,
                    category = assetTrades.first().categoryEnum(),
                    tradeCount = assetTrades.size,
                    winCount = assetWins,
                    lossCount = assetLosses,
                    winRate = (assetWins.toDouble() / assetTrades.size) * 100.0,
                    netPnl = assetNet,
                    averageRr = assetTrades.map { it.riskRewardRatio }.average(),
                    quoteCurrency = primaryCurrency,
                    monetaryAvailable = allMonetary
                )
            }
            .sortedByDescending { it.netPnl }

        val usdAssetBreakdown = assetBreakdown.filter {
            it.monetaryAvailable && it.quoteCurrency.equals("USD", ignoreCase = true)
        }
        val mostProfitableAsset = usdAssetBreakdown.maxByOrNull { it.netPnl } ?: assetBreakdown.firstOrNull()
        val leastProfitableAsset = usdAssetBreakdown.minByOrNull { it.netPnl } ?: assetBreakdown.lastOrNull()

        // Category comparison: Gold, Silver, Forex, Indices, Crypto (+ Custom if present)
        val comparisonBuckets = listOf("Gold", "Silver", "Forex", "Indices", "Crypto")
        val groupedComparison = sortedChronological.groupBy { trade ->
            when {
                trade.assetSymbol.equals("XAUUSD", ignoreCase = true) -> "Gold"
                trade.assetSymbol.equals("XAGUSD", ignoreCase = true) -> "Silver"
                trade.categoryEnum() == AssetCategory.FOREX -> "Forex"
                trade.categoryEnum() == AssetCategory.INDICES -> "Indices"
                trade.categoryEnum() == AssetCategory.CRYPTO -> "Crypto"
                else -> "Other"
            }
        }
        val allBucketNames = comparisonBuckets + if (groupedComparison.containsKey("Other")) listOf("Other") else emptyList()
        val categoryComparison = allBucketNames.map { bucket ->
            val list = groupedComparison[bucket].orEmpty()
            val cWins = list.count { it.outcomeEnum() == TradeOutcome.PROFIT }
            val cLosses = list.count { it.outcomeEnum() == TradeOutcome.LOSS }
            val cNet = list
                .filter { it.monetaryPnlAvailable && it.quoteCurrency.equals("USD", ignoreCase = true) }
                .sumOf { it.grossProfitLoss }
            CategoryPerformance(
                groupLabel = bucket,
                tradeCount = list.size,
                winCount = cWins,
                lossCount = cLosses,
                winRate = if (list.isNotEmpty()) (cWins.toDouble() / list.size) * 100.0 else 0.0,
                netPnl = cNet,
                averageRr = if (list.isNotEmpty()) list.map { it.riskRewardRatio }.average() else 0.0
            )
        }

        return DashboardStats(
            totalTrades = totalTrades,
            winningTrades = wins.size,
            losingTrades = losses.size,
            breakevenTrades = breakevens.size,
            winRate = winRate,
            totalGrossProfit = totalGrossProfit,
            totalGrossLoss = totalGrossLoss,
            netProfitLoss = netPnl,
            averageRiskReward = avgRr,
            bestTrade = bestTrade,
            worstTrade = worstTrade,
            averageDurationMinutes = avgDuration,
            averageWinningTrade = avgWin,
            averageLosingTrade = avgLoss,
            largestWinningTrade = largestWin,
            largestLosingTrade = largestLoss,
            totalTradingDays = distinctDays.size,
            mostProfitableAsset = mostProfitableAsset,
            leastProfitableAsset = leastProfitableAsset,
            hasNonUsdTrades = hasNonUsdTrades,
            dailySeries = dailySeries,
            monthlySeries = monthlySeries,
            assetBreakdown = assetBreakdown,
            equityCurve = equityCurve,
            categoryComparison = categoryComparison
        )
    }

    fun startOfDay(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun utcPickerMillisToLocalDay(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }
}
