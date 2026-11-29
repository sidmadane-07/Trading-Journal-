package com.example

import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculator
import com.example.model.AssetCategory
import com.example.model.CalculationMode
import com.example.model.Trade
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeCalculatorTest {

    @Test
    fun `XAUUSD Gold BUY profit calculates exact 100 oz contract P&L and 1 to 2 RR`() {
        val result = TradeCalculator.calculate(
            symbol = "XAUUSD",
            direction = TradeDirection.BUY,
            entryPrice = 2650.0,
            exitPrice = 2670.0,
            stopLoss = 2640.0,
            takeProfit = 2680.0,
            positionSize = 0.5
        )
        assertTrue(result.isValid)
        assertEquals(20.0, result.priceDifference, 1e-6)
        assertEquals(10.0, result.riskDistance, 1e-6)
        assertEquals(2.0, result.actualRiskRewardRatio, 1e-6)
        val potentialRr = result.potentialRiskRewardRatio
        assertNotNull(potentialRr)
        assertEquals(3.0, potentialRr!!, 1e-6)
        assertEquals("1:2", TradeCalculator.formatRiskReward(result.actualRiskRewardRatio))
        assertEquals("1:3", TradeCalculator.formatRiskReward(potentialRr))
        assertEquals(TradeOutcome.PROFIT, result.calculatedOutcome)
        // 20 price move * 0.5 lots * 100 oz = $1,000
        assertEquals(1000.0, result.grossProfitLoss, 1e-6)
        assertTrue(result.monetaryPnlAvailable)
        assertEquals("USD", result.quoteCurrency)
    }

    @Test
    fun `XAUUSD Gold SELL profit and SELL loss calculate correctly`() {
        val sellWin = TradeCalculator.calculate(
            symbol = "XAUUSD",
            direction = TradeDirection.SELL,
            entryPrice = 2680.0,
            exitPrice = 2665.0,
            stopLoss = 2690.0,
            takeProfit = null,
            positionSize = 1.0
        )
        assertTrue(sellWin.isValid)
        assertEquals(15.0, sellWin.priceDifference, 1e-6)
        assertEquals(10.0, sellWin.riskDistance, 1e-6)
        assertEquals(1.5, sellWin.actualRiskRewardRatio, 1e-6)
        assertEquals("1:1.5", TradeCalculator.formatRiskReward(sellWin.actualRiskRewardRatio))
        assertEquals(TradeOutcome.PROFIT, sellWin.calculatedOutcome)
        assertEquals(1500.0, sellWin.grossProfitLoss, 1e-6)

        val sellLoss = TradeCalculator.calculate(
            symbol = "XAUUSD",
            direction = TradeDirection.SELL,
            entryPrice = 2680.0,
            exitPrice = 2690.0,
            stopLoss = 2690.0,
            takeProfit = null,
            positionSize = 0.2
        )
        assertTrue(sellLoss.isValid)
        assertEquals(-10.0, sellLoss.priceDifference, 1e-6)
        assertEquals(TradeOutcome.LOSS, sellLoss.calculatedOutcome)
        assertEquals(-200.0, sellLoss.grossProfitLoss, 1e-6)
    }

    @Test
    fun `XAGUSD Silver BUY and SELL use 5000 oz contract specification`() {
        val buy = TradeCalculator.calculate(
            symbol = "XAGUSD",
            direction = TradeDirection.BUY,
            entryPrice = 31.000,
            exitPrice = 31.400,
            stopLoss = 30.800,
            takeProfit = null,
            positionSize = 0.1
        )
        assertTrue(buy.isValid)
        assertEquals(0.4, buy.priceDifference, 1e-6)
        assertEquals(0.2, buy.riskDistance, 1e-6)
        assertEquals(2.0, buy.actualRiskRewardRatio, 1e-6)
        // 0.4 * 0.1 lots * 5000 oz = $200
        assertEquals(200.0, buy.grossProfitLoss, 1e-6)

        val sell = TradeCalculator.calculate(
            symbol = "XAGUSD",
            direction = TradeDirection.SELL,
            entryPrice = 31.500,
            exitPrice = 31.300,
            stopLoss = 31.700,
            takeProfit = null,
            positionSize = 0.5
        )
        assertTrue(sell.isValid)
        assertEquals(TradeOutcome.PROFIT, sell.calculatedOutcome)
        // 0.2 * 0.5 * 5000 = $500
        assertEquals(500.0, sell.grossProfitLoss, 1e-6)
    }

    @Test
    fun `Forex direct EURUSD and indirect USDJPY calculate accurate USD P&L for BUY and SELL`() {
        val eurBuy = TradeCalculator.calculate(
            symbol = "EURUSD",
            direction = TradeDirection.BUY,
            entryPrice = 1.08000,
            exitPrice = 1.08500,
            stopLoss = 1.07750,
            takeProfit = null,
            positionSize = 1.0
        )
        assertTrue(eurBuy.isValid)
        assertEquals(0.005, eurBuy.priceDifference, 1e-8)
        assertEquals(2.0, eurBuy.actualRiskRewardRatio, 1e-6)
        // 0.005 * 1.0 * 100,000 = $500
        assertEquals(500.0, eurBuy.grossProfitLoss, 1e-4)

        val usdJpySell = TradeCalculator.calculate(
            symbol = "USDJPY",
            direction = TradeDirection.SELL,
            entryPrice = 151.000,
            exitPrice = 150.000,
            stopLoss = 151.500,
            takeProfit = null,
            positionSize = 1.0
        )
        assertTrue(usdJpySell.isValid)
        assertEquals(1.0, usdJpySell.priceDifference, 1e-6)
        assertEquals(2.0, usdJpySell.actualRiskRewardRatio, 1e-6)
        // (1.0 * 1.0 * 100,000) / 150.0 = $666.6667
        assertEquals(666.6667, usdJpySell.grossProfitLoss, 1e-2)
        assertEquals("USD", usdJpySell.quoteCurrency)
    }

    @Test
    fun `Forex cross GBPJPY quotes JPY by default and allows custom USD multiplier`() {
        val crossDefault = TradeCalculator.calculate(
            symbol = "GBPJPY",
            direction = TradeDirection.BUY,
            entryPrice = 192.000,
            exitPrice = 193.000,
            stopLoss = 191.500,
            takeProfit = null,
            positionSize = 0.5
        )
        assertTrue(crossDefault.isValid)
        assertEquals("JPY", crossDefault.quoteCurrency)
        assertEquals(50_000.0, crossDefault.grossProfitLoss, 1e-4)
        assertNotNull(crossDefault.warningMessage)

        val crossCustom = TradeCalculator.calculate(
            symbol = "GBPJPY",
            direction = TradeDirection.BUY,
            entryPrice = 192.000,
            exitPrice = 193.000,
            stopLoss = 191.500,
            takeProfit = null,
            positionSize = 0.5,
            customMultiplier = 650.0
        )
        assertTrue(crossCustom.isValid)
        assertEquals("USD", crossCustom.quoteCurrency)
        assertEquals(325.0, crossCustom.grossProfitLoss, 1e-4)
    }

    @Test
    fun `Crypto BTCUSD and SOLUSD BUY and SELL use coin unit multiplier`() {
        val btcBuy = TradeCalculator.calculate(
            symbol = "BTCUSD",
            direction = TradeDirection.BUY,
            entryPrice = 90000.0,
            exitPrice = 93000.0,
            stopLoss = 89000.0,
            takeProfit = 94000.0,
            positionSize = 0.25
        )
        assertTrue(btcBuy.isValid)
        assertEquals(3.0, btcBuy.actualRiskRewardRatio, 1e-6)
        assertEquals(4.0, btcBuy.potentialRiskRewardRatio!!, 1e-6)
        // 3000 * 0.25 * 1.0 = $750
        assertEquals(750.0, btcBuy.grossProfitLoss, 1e-6)

        val solSell = TradeCalculator.calculate(
            symbol = "SOLUSD",
            direction = TradeDirection.SELL,
            entryPrice = 220.0,
            exitPrice = 200.0,
            stopLoss = 230.0,
            takeProfit = null,
            positionSize = 10.0
        )
        assertTrue(solSell.isValid)
        assertEquals(2.0, solSell.actualRiskRewardRatio, 1e-6)
        assertEquals(200.0, solSell.grossProfitLoss, 1e-6)
    }

    @Test
    fun `Custom symbol without multiplier returns Price Movement Only and never fabricates monetary profit`() {
        val customNoSpec = TradeCalculator.calculate(
            symbol = "MYINDEX99",
            direction = TradeDirection.BUY,
            entryPrice = 500.0,
            exitPrice = 520.0,
            stopLoss = 490.0,
            takeProfit = null,
            positionSize = 2.0
        )
        assertTrue(customNoSpec.isValid)
        assertFalse(customNoSpec.monetaryPnlAvailable)
        assertEquals(CalculationMode.PRICE_MOVEMENT_ONLY, customNoSpec.calculationMode)
        assertEquals(0.0, customNoSpec.grossProfitLoss, 1e-6)
        assertEquals("Price Move Only", TradeCalculator.formatSignedMoney(0.0, "PTS", false))
        assertEquals(2.0, customNoSpec.actualRiskRewardRatio, 1e-6)
    }

    @Test
    fun `Validation rejects wrong stop-loss placement and zero risk distance without dividing by zero`() {
        // BUY with SL == Entry (zero risk distance)
        val buyZeroRisk = TradeCalculator.calculate(
            symbol = "XAUUSD",
            direction = TradeDirection.BUY,
            entryPrice = 2650.0,
            exitPrice = 2660.0,
            stopLoss = 2650.0,
            takeProfit = null,
            positionSize = 1.0
        )
        assertFalse(buyZeroRisk.isValid)
        assertNotNull(buyZeroRisk.validationError)

        // BUY with SL > Entry
        val buyWrongSl = TradeCalculator.calculate(
            symbol = "XAUUSD",
            direction = TradeDirection.BUY,
            entryPrice = 2650.0,
            exitPrice = 2660.0,
            stopLoss = 2665.0,
            takeProfit = null,
            positionSize = 1.0
        )
        assertFalse(buyWrongSl.isValid)

        // SELL with SL <= Entry
        val sellWrongSl = TradeCalculator.calculate(
            symbol = "EURUSD",
            direction = TradeDirection.SELL,
            entryPrice = 1.0800,
            exitPrice = 1.0750,
            stopLoss = 1.0780,
            takeProfit = null,
            positionSize = 1.0
        )
        assertFalse(sellWrongSl.isValid)
    }

    @Test
    fun `AnalyticsEngine aggregates win rate, net P&L, and category comparisons accurately`() {
        val now = 1764000000000L
        val trades = listOf(
            Trade(
                id = "t1",
                tradeDateEpochMs = now,
                assetSymbol = "XAUUSD",
                assetCategory = AssetCategory.COMMODITIES.name,
                direction = TradeDirection.BUY.name,
                entryPrice = 2600.0,
                exitPrice = 2620.0,
                stopLoss = 2590.0,
                positionSize = 1.0,
                contractMultiplier = 100.0,
                outcome = TradeOutcome.PROFIT.name,
                durationMinutes = 60L,
                priceDifference = 20.0,
                riskDistance = 10.0,
                riskRewardRatio = 2.0,
                grossProfitLoss = 2000.0,
                monetaryPnlAvailable = true,
                quoteCurrency = "USD"
            ),
            Trade(
                id = "t2",
                tradeDateEpochMs = now + 86_400_000L,
                assetSymbol = "BTCUSD",
                assetCategory = AssetCategory.CRYPTO.name,
                direction = TradeDirection.SELL.name,
                entryPrice = 90000.0,
                exitPrice = 91000.0,
                stopLoss = 91000.0,
                positionSize = 0.5,
                contractMultiplier = 1.0,
                outcome = TradeOutcome.LOSS.name,
                durationMinutes = 120L,
                priceDifference = -1000.0,
                riskDistance = 1000.0,
                riskRewardRatio = 1.0,
                grossProfitLoss = -500.0,
                monetaryPnlAvailable = true,
                quoteCurrency = "USD"
            )
        )

        val stats = AnalyticsEngine.computeStats(trades)
        assertEquals(2, stats.totalTrades)
        assertEquals(1, stats.winningTrades)
        assertEquals(1, stats.losingTrades)
        assertEquals(50.0, stats.winRate, 1e-6)
        assertEquals(2000.0, stats.totalGrossProfit, 1e-6)
        assertEquals(500.0, stats.totalGrossLoss, 1e-6)
        assertEquals(1500.0, stats.netProfitLoss, 1e-6)
        assertEquals(1.5, stats.averageRiskReward, 1e-6)
        assertEquals(90.0, stats.averageDurationMinutes, 1e-6)
        assertEquals(2, stats.totalTradingDays)
        assertEquals("XAUUSD", stats.mostProfitableAsset?.symbol)
        assertEquals("BTCUSD", stats.leastProfitableAsset?.symbol)
    }
}
