package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AssetCategory(val label: String) {
    COMMODITIES("Commodities"),
    FOREX("Forex"),
    INDICES("Indices"),
    CRYPTO("Crypto"),
    CUSTOM("Custom");

    companion object {
        fun safeValueOf(raw: String?): AssetCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

enum class TradeDirection(val label: String) {
    BUY("BUY"),
    SELL("SELL");

    companion object {
        fun safeValueOf(raw: String?): TradeDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUY
    }
}

enum class TradeOutcome(val label: String) {
    PROFIT("PROFIT"),
    LOSS("LOSS"),
    BREAKEVEN("BREAKEVEN");

    companion object {
        fun safeValueOf(raw: String?): TradeOutcome =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BREAKEVEN
    }
}

enum class CalculationMode {
    DIRECT_USD,
    INDIRECT_USD,
    QUOTE_CURRENCY,
    CUSTOM_MULTIPLIER,
    PRICE_MOVEMENT_ONLY;

    companion object {
        fun safeValueOf(raw: String?): CalculationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRICE_MOVEMENT_ONLY
    }
}

data class InstrumentSpec(
    val symbol: String,
    val displayName: String,
    val category: AssetCategory,
    val contractMultiplier: Double,
    val calculationMode: CalculationMode,
    val quoteCurrency: String,
    val priceDecimals: Int,
    val specDescription: String,
    val unitLabel: String = "Lots"
)

object InstrumentCatalog {
    val allInstruments: List<InstrumentSpec> = listOf(
        // Commodities
        InstrumentSpec(
            symbol = "XAUUSD",
            displayName = "XAUUSD – Gold",
            category = AssetCategory.COMMODITIES,
            contractMultiplier = 100.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "100 troy oz / lot (USD)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "XAGUSD",
            displayName = "XAGUSD – Silver",
            category = AssetCategory.COMMODITIES,
            contractMultiplier = 5000.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 3,
            specDescription = "5,000 troy oz / lot (USD)",
            unitLabel = "Lots"
        ),
        // Forex Direct USD-quoted
        InstrumentSpec(
            symbol = "EURUSD",
            displayName = "EURUSD",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "GBPUSD",
            displayName = "GBPUSD",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "AUDUSD",
            displayName = "AUDUSD",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "NZDUSD",
            displayName = "NZDUSD",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD)",
            unitLabel = "Lots"
        ),
        // Forex Indirect USD-base (converted via exit price)
        InstrumentSpec(
            symbol = "USDJPY",
            displayName = "USDJPY",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.INDIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 3,
            specDescription = "100,000 units / lot (USD conv.)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "USDCHF",
            displayName = "USDCHF",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.INDIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD conv.)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "USDCAD",
            displayName = "USDCAD",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.INDIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 5,
            specDescription = "100,000 units / lot (USD conv.)",
            unitLabel = "Lots"
        ),
        // Forex Cross Pairs (JPY quoted unless user supplies custom USD multiplier)
        InstrumentSpec(
            symbol = "EURJPY",
            displayName = "EURJPY",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.QUOTE_CURRENCY,
            quoteCurrency = "JPY",
            priceDecimals = 3,
            specDescription = "100,000 units / lot (JPY quoted)",
            unitLabel = "Lots"
        ),
        InstrumentSpec(
            symbol = "GBPJPY",
            displayName = "GBPJPY",
            category = AssetCategory.FOREX,
            contractMultiplier = 100_000.0,
            calculationMode = CalculationMode.QUOTE_CURRENCY,
            quoteCurrency = "JPY",
            priceDecimals = 3,
            specDescription = "100,000 units / lot (JPY quoted)",
            unitLabel = "Lots"
        ),
        // Indices
        InstrumentSpec(
            symbol = "US30",
            displayName = "US30 – Dow Jones",
            category = AssetCategory.INDICES,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "$1 / point / contract (USD)",
            unitLabel = "Contracts"
        ),
        InstrumentSpec(
            symbol = "NAS100",
            displayName = "NAS100 – Nasdaq 100",
            category = AssetCategory.INDICES,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "$1 / point / contract (USD)",
            unitLabel = "Contracts"
        ),
        InstrumentSpec(
            symbol = "SPX500",
            displayName = "SPX500 – S&P 500",
            category = AssetCategory.INDICES,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "$1 / point / contract (USD)",
            unitLabel = "Contracts"
        ),
        // Cryptocurrency (1 coin/unit per 1.0 position size)
        InstrumentSpec(
            symbol = "BTCUSD",
            displayName = "BTCUSD – Bitcoin",
            category = AssetCategory.CRYPTO,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "1 BTC / unit (USD)",
            unitLabel = "Coins"
        ),
        InstrumentSpec(
            symbol = "ETHUSD",
            displayName = "ETHUSD – Ethereum",
            category = AssetCategory.CRYPTO,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "1 ETH / unit (USD)",
            unitLabel = "Coins"
        ),
        InstrumentSpec(
            symbol = "BNBUSD",
            displayName = "BNBUSD – BNB",
            category = AssetCategory.CRYPTO,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "1 BNB / unit (USD)",
            unitLabel = "Coins"
        ),
        InstrumentSpec(
            symbol = "SOLUSD",
            displayName = "SOLUSD – Solana",
            category = AssetCategory.CRYPTO,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 2,
            specDescription = "1 SOL / unit (USD)",
            unitLabel = "Coins"
        ),
        InstrumentSpec(
            symbol = "XRPUSD",
            displayName = "XRPUSD – Ripple",
            category = AssetCategory.CRYPTO,
            contractMultiplier = 1.0,
            calculationMode = CalculationMode.DIRECT_USD,
            quoteCurrency = "USD",
            priceDecimals = 4,
            specDescription = "1 XRP / unit (USD)",
            unitLabel = "Coins"
        )
    )

    fun byCategory(category: AssetCategory): List<InstrumentSpec> =
        allInstruments.filter { it.category == category }

    fun findBySymbol(symbol: String): InstrumentSpec? =
        allInstruments.firstOrNull { it.symbol.equals(symbol.trim(), ignoreCase = true) }
}

@Keep
@IgnoreExtraProperties
data class Trade(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tradeDateEpochMs: Long = 0L,
    val assetSymbol: String = "",
    val assetCategory: String = AssetCategory.COMMODITIES.name,
    val direction: String = TradeDirection.BUY.name,
    val entryPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double? = null,
    val positionSize: Double = 0.0,
    val contractMultiplier: Double = 0.0,
    val instrumentSpec: String = "",
    val calculationMode: String = CalculationMode.DIRECT_USD.name,
    val quoteCurrency: String = "USD",
    val outcome: String = TradeOutcome.BREAKEVEN.name,
    val durationMinutes: Long = 0L,
    val priceDifference: Double = 0.0,
    val riskDistance: Double = 0.0,
    val riskRewardRatio: Double = 0.0,
    val grossProfitLoss: Double = 0.0,
    val monetaryPnlAvailable: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun directionEnum(): TradeDirection = TradeDirection.safeValueOf(direction)
    fun categoryEnum(): AssetCategory = AssetCategory.safeValueOf(assetCategory)
    fun outcomeEnum(): TradeOutcome = TradeOutcome.safeValueOf(outcome)
    fun calculationModeEnum(): CalculationMode = CalculationMode.safeValueOf(calculationMode)
}

enum class DateFilterOption(val label: String) {
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom"),
    ALL("All Time")
}

data class DailyPnlPoint(
    val dayLabel: String,
    val epochDayMs: Long,
    val netPnl: Double,
    val tradeCount: Int
)

data class MonthlyPnlPoint(
    val monthLabel: String,
    val year: Int,
    val month: Int,
    val netPnl: Double,
    val tradeCount: Int
)

data class EquityPoint(
    val label: String,
    val tradeIndex: Int,
    val cumulativePnl: Double,
    val tradePnl: Double
)

data class AssetPerformance(
    val symbol: String,
    val category: AssetCategory,
    val tradeCount: Int,
    val winCount: Int,
    val lossCount: Int,
    val winRate: Double,
    val netPnl: Double,
    val averageRr: Double,
    val quoteCurrency: String,
    val monetaryAvailable: Boolean
)

data class CategoryPerformance(
    val groupLabel: String,
    val tradeCount: Int,
    val winCount: Int,
    val lossCount: Int,
    val winRate: Double,
    val netPnl: Double,
    val averageRr: Double
)

data class DashboardStats(
    val totalTrades: Int = 0,
    val winningTrades: Int = 0,
    val losingTrades: Int = 0,
    val breakevenTrades: Int = 0,
    val winRate: Double = 0.0,
    val totalGrossProfit: Double = 0.0,
    val totalGrossLoss: Double = 0.0,
    val netProfitLoss: Double = 0.0,
    val averageRiskReward: Double = 0.0,
    val bestTrade: Trade? = null,
    val worstTrade: Trade? = null,
    val averageDurationMinutes: Double = 0.0,
    val averageWinningTrade: Double = 0.0,
    val averageLosingTrade: Double = 0.0,
    val largestWinningTrade: Double = 0.0,
    val largestLosingTrade: Double = 0.0,
    val totalTradingDays: Int = 0,
    val mostProfitableAsset: AssetPerformance? = null,
    val leastProfitableAsset: AssetPerformance? = null,
    val hasNonUsdTrades: Boolean = false,
    val dailySeries: List<DailyPnlPoint> = emptyList(),
    val monthlySeries: List<MonthlyPnlPoint> = emptyList(),
    val assetBreakdown: List<AssetPerformance> = emptyList(),
    val equityCurve: List<EquityPoint> = emptyList(),
    val categoryComparison: List<CategoryPerformance> = emptyList()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
