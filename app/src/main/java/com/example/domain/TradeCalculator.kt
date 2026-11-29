package com.example.domain

import com.example.model.AssetCategory
import com.example.model.CalculationMode
import com.example.model.InstrumentCatalog
import com.example.model.InstrumentSpec
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

data class TradeCalculationResult(
    val isValid: Boolean,
    val validationError: String? = null,
    val priceDifference: Double = 0.0,
    val riskDistance: Double = 0.0,
    val actualRiskRewardRatio: Double = 0.0,
    val potentialRiskRewardRatio: Double? = null,
    val calculatedOutcome: TradeOutcome = TradeOutcome.BREAKEVEN,
    val grossProfitLoss: Double = 0.0,
    val monetaryPnlAvailable: Boolean = false,
    val calculationMode: CalculationMode = CalculationMode.PRICE_MOVEMENT_ONLY,
    val contractMultiplier: Double = 0.0,
    val quoteCurrency: String = "PTS",
    val instrumentSpecLabel: String = "Price Movement Only",
    val warningMessage: String? = null
)

object TradeCalculator {

    private const val EPSILON = 1e-10

    fun calculate(
        symbol: String,
        direction: TradeDirection,
        entryPrice: Double?,
        exitPrice: Double?,
        stopLoss: Double?,
        takeProfit: Double?,
        positionSize: Double?,
        customMultiplier: Double? = null
    ): TradeCalculationResult {
        val cleanSymbol = symbol.trim().uppercase(Locale.US)
        if (cleanSymbol.isEmpty()) {
            return TradeCalculationResult(
                isValid = false,
                validationError = "Please select or enter a trading symbol."
            )
        }
        if (entryPrice == null || exitPrice == null || stopLoss == null || positionSize == null) {
            return TradeCalculationResult(
                isValid = false,
                validationError = "Enter Entry Price, Exit Price, Stop-Loss, and Position Size."
            )
        }
        if (entryPrice <= 0.0 || exitPrice <= 0.0 || stopLoss <= 0.0 || positionSize <= 0.0) {
            return TradeCalculationResult(
                isValid = false,
                validationError = "Entry, Exit, Stop-Loss, and Position Size must be greater than zero."
            )
        }
        if (takeProfit != null && takeProfit <= 0.0) {
            return TradeCalculationResult(
                isValid = false,
                validationError = "Take-Profit must be greater than zero when provided."
            )
        }
        if (customMultiplier != null && customMultiplier <= 0.0) {
            return TradeCalculationResult(
                isValid = false,
                validationError = "Contract multiplier must be greater than zero."
            )
        }

        val priceDifference: Double
        val riskDistance: Double

        when (direction) {
            TradeDirection.BUY -> {
                priceDifference = exitPrice - entryPrice
                riskDistance = entryPrice - stopLoss
                if (stopLoss >= entryPrice || riskDistance <= EPSILON) {
                    return TradeCalculationResult(
                        isValid = false,
                        validationError = "For a BUY trade, Stop-Loss must be strictly below Entry Price (Risk Distance > 0)."
                    )
                }
                if (takeProfit != null && takeProfit <= entryPrice) {
                    return TradeCalculationResult(
                        isValid = false,
                        validationError = "For a BUY trade, Take-Profit must be above Entry Price."
                    )
                }
            }
            TradeDirection.SELL -> {
                priceDifference = entryPrice - exitPrice
                riskDistance = stopLoss - entryPrice
                if (stopLoss <= entryPrice || riskDistance <= EPSILON) {
                    return TradeCalculationResult(
                        isValid = false,
                        validationError = "For a SELL trade, Stop-Loss must be strictly above Entry Price (Risk Distance > 0)."
                    )
                }
                if (takeProfit != null && takeProfit >= entryPrice) {
                    return TradeCalculationResult(
                        isValid = false,
                        validationError = "For a SELL trade, Take-Profit must be below Entry Price."
                    )
                }
            }
        }

        val actualRr = abs(priceDifference) / riskDistance
        val potentialRr = takeProfit?.let { tp -> abs(tp - entryPrice) / riskDistance }

        val calculatedOutcome = when {
            priceDifference > EPSILON -> TradeOutcome.PROFIT
            priceDifference < -EPSILON -> TradeOutcome.LOSS
            else -> TradeOutcome.BREAKEVEN
        }

        val spec: InstrumentSpec? = InstrumentCatalog.findBySymbol(cleanSymbol)

        return when {
            customMultiplier != null && customMultiplier > 0.0 -> {
                val pnl = priceDifference * positionSize * customMultiplier
                TradeCalculationResult(
                    isValid = true,
                    priceDifference = priceDifference,
                    riskDistance = riskDistance,
                    actualRiskRewardRatio = actualRr,
                    potentialRiskRewardRatio = potentialRr,
                    calculatedOutcome = calculatedOutcome,
                    grossProfitLoss = pnl,
                    monetaryPnlAvailable = true,
                    calculationMode = CalculationMode.CUSTOM_MULTIPLIER,
                    contractMultiplier = customMultiplier,
                    quoteCurrency = "USD",
                    instrumentSpecLabel = "Custom multiplier (${formatNumber(customMultiplier, 2)} / unit)"
                )
            }
            spec != null -> {
                when (spec.calculationMode) {
                    CalculationMode.DIRECT_USD -> {
                        val pnl = priceDifference * positionSize * spec.contractMultiplier
                        TradeCalculationResult(
                            isValid = true,
                            priceDifference = priceDifference,
                            riskDistance = riskDistance,
                            actualRiskRewardRatio = actualRr,
                            potentialRiskRewardRatio = potentialRr,
                            calculatedOutcome = calculatedOutcome,
                            grossProfitLoss = pnl,
                            monetaryPnlAvailable = true,
                            calculationMode = CalculationMode.DIRECT_USD,
                            contractMultiplier = spec.contractMultiplier,
                            quoteCurrency = "USD",
                            instrumentSpecLabel = spec.specDescription
                        )
                    }
                    CalculationMode.INDIRECT_USD -> {
                        val pnl = (priceDifference * positionSize * spec.contractMultiplier) / exitPrice
                        TradeCalculationResult(
                            isValid = true,
                            priceDifference = priceDifference,
                            riskDistance = riskDistance,
                            actualRiskRewardRatio = actualRr,
                            potentialRiskRewardRatio = potentialRr,
                            calculatedOutcome = calculatedOutcome,
                            grossProfitLoss = pnl,
                            monetaryPnlAvailable = true,
                            calculationMode = CalculationMode.INDIRECT_USD,
                            contractMultiplier = spec.contractMultiplier,
                            quoteCurrency = "USD",
                            instrumentSpecLabel = spec.specDescription
                        )
                    }
                    CalculationMode.QUOTE_CURRENCY -> {
                        val pnl = priceDifference * positionSize * spec.contractMultiplier
                        TradeCalculationResult(
                            isValid = true,
                            priceDifference = priceDifference,
                            riskDistance = riskDistance,
                            actualRiskRewardRatio = actualRr,
                            potentialRiskRewardRatio = potentialRr,
                            calculatedOutcome = calculatedOutcome,
                            grossProfitLoss = pnl,
                            monetaryPnlAvailable = true,
                            calculationMode = CalculationMode.QUOTE_CURRENCY,
                            contractMultiplier = spec.contractMultiplier,
                            quoteCurrency = spec.quoteCurrency,
                            instrumentSpecLabel = spec.specDescription,
                            warningMessage = "Cross pair P/L is quoted in ${spec.quoteCurrency}. Enter a custom multiplier to convert to USD."
                        )
                    }
                    else -> priceMovementOnlyResult(
                        priceDifference = priceDifference,
                        riskDistance = riskDistance,
                        actualRr = actualRr,
                        potentialRr = potentialRr,
                        calculatedOutcome = calculatedOutcome
                    )
                }
            }
            else -> priceMovementOnlyResult(
                priceDifference = priceDifference,
                riskDistance = riskDistance,
                actualRr = actualRr,
                potentialRr = potentialRr,
                calculatedOutcome = calculatedOutcome
            )
        }
    }

    private fun priceMovementOnlyResult(
        priceDifference: Double,
        riskDistance: Double,
        actualRr: Double,
        potentialRr: Double?,
        calculatedOutcome: TradeOutcome
    ): TradeCalculationResult = TradeCalculationResult(
        isValid = true,
        priceDifference = priceDifference,
        riskDistance = riskDistance,
        actualRiskRewardRatio = actualRr,
        potentialRiskRewardRatio = potentialRr,
        calculatedOutcome = calculatedOutcome,
        grossProfitLoss = 0.0,
        monetaryPnlAvailable = false,
        calculationMode = CalculationMode.PRICE_MOVEMENT_ONLY,
        contractMultiplier = 0.0,
        quoteCurrency = "PTS",
        instrumentSpecLabel = "Price Movement Only (No Contract Spec)",
        warningMessage = "Contract specification unavailable for custom symbol. Enter a contract multiplier for monetary P/L, or save as Price Movement Only."
    )

    fun resolveCategory(symbol: String, selectedCategory: AssetCategory): AssetCategory {
        val spec = InstrumentCatalog.findBySymbol(symbol)
        return spec?.category ?: selectedCategory
    }

    fun formatRiskReward(ratio: Double): String {
        if (!ratio.isFinite() || ratio < 0.0) return "1:0"
        val rounded = (ratio * 100.0).toLong() / 100.0
        val df = DecimalFormat("0.##", DecimalFormatSymbols(Locale.US))
        return "1:${df.format(rounded)}"
    }

    fun formatSignedMoney(amount: Double, currency: String = "USD", monetaryAvailable: Boolean = true): String {
        if (!monetaryAvailable) return "Price Move Only"
        val symbol = currencyPrefix(currency)
        val absFormatted = formatNumber(abs(amount), if (currency == "JPY") 0 else 2)
        return when {
            amount > 0.004 -> "+$symbol$absFormatted"
            amount < -0.004 -> "-$symbol$absFormatted"
            else -> "${symbol}0.00"
        }
    }

    fun formatMoney(amount: Double, currency: String = "USD"): String {
        val symbol = currencyPrefix(currency)
        val absFormatted = formatNumber(abs(amount), if (currency == "JPY") 0 else 2)
        return if (amount < -0.004) "-$symbol$absFormatted" else "$symbol$absFormatted"
    }

    fun formatPrice(price: Double, symbol: String = ""): String {
        val decimals = InstrumentCatalog.findBySymbol(symbol)?.priceDecimals
            ?: when {
                abs(price) < 10.0 -> 5
                abs(price) < 500.0 -> 3
                else -> 2
            }
        val pattern = if (decimals <= 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        return df.format(price)
    }

    fun formatSignedPriceDiff(diff: Double, symbol: String = ""): String {
        val formatted = formatPrice(abs(diff), symbol)
        return when {
            diff > EPSILON -> "+$formatted"
            diff < -EPSILON -> "-$formatted"
            else -> formatted
        }
    }

    fun formatDuration(totalMinutes: Long): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0L)
        val hours = safeMinutes / 60L
        val mins = safeMinutes % 60L
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h 0m"
            else -> "${mins}m"
        }
    }

    fun formatNumber(value: Double, decimals: Int = 2): String {
        val pattern = if (decimals <= 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        return df.format(value)
    }

    private fun currencyPrefix(currency: String): String = when (currency.uppercase(Locale.US)) {
        "USD" -> "$"
        "JPY" -> "¥"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> "$currency "
    }
}
