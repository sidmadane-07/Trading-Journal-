package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupSerializer
import com.example.domain.AnalyticsEngine
import com.example.model.AssetCategory
import com.example.model.CalculationMode
import com.example.model.Trade
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name and branding strings resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Gold Edge", context.getString(R.string.app_name))
        assertEquals("GOLD EDGE", context.getString(R.string.brand_title))
    }

    @Test
    fun `BackupSerializer round-trips trades cleanly and monthly filter scopes trades accurately`() {
        val novCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 15)
        }
        val octCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.OCTOBER)
            set(Calendar.DAY_OF_MONTH, 10)
        }
        val trades = listOf(
            Trade(
                id = "trd_nov_1",
                userId = "u1",
                tradeDateEpochMs = novCal.timeInMillis,
                assetSymbol = "XAUUSD",
                assetCategory = AssetCategory.COMMODITIES.name,
                direction = TradeDirection.BUY.name,
                entryPrice = 2650.0,
                exitPrice = 2675.0,
                stopLoss = 2640.0,
                takeProfit = 2680.0,
                positionSize = 1.0,
                contractMultiplier = 100.0,
                instrumentSpec = "100 troy oz / lot (USD)",
                calculationMode = CalculationMode.DIRECT_USD.name,
                quoteCurrency = "USD",
                outcome = TradeOutcome.PROFIT.name,
                durationMinutes = 85L,
                priceDifference = 25.0,
                riskDistance = 10.0,
                riskRewardRatio = 2.5,
                grossProfitLoss = 2500.0,
                monetaryPnlAvailable = true
            ),
            Trade(
                id = "trd_oct_1",
                userId = "u1",
                tradeDateEpochMs = octCal.timeInMillis,
                assetSymbol = "BTCUSD",
                assetCategory = AssetCategory.CRYPTO.name,
                direction = TradeDirection.SELL.name,
                entryPrice = 92000.0,
                exitPrice = 90000.0,
                stopLoss = 93000.0,
                positionSize = 0.5,
                contractMultiplier = 1.0,
                instrumentSpec = "1 BTC / unit (USD)",
                calculationMode = CalculationMode.DIRECT_USD.name,
                quoteCurrency = "USD",
                outcome = TradeOutcome.PROFIT.name,
                durationMinutes = 45L,
                priceDifference = 2000.0,
                riskDistance = 1000.0,
                riskRewardRatio = 2.0,
                grossProfitLoss = 1000.0,
                monetaryPnlAvailable = true
            )
        )

        val json = BackupSerializer.toJson(trades)
        assertTrue(json.contains("GOLD EDGE"))
        val restored = BackupSerializer.fromJson(json)
        assertEquals(2, restored.size)
        assertEquals("trd_nov_1", restored[0].first)
        assertEquals("XAUUSD", restored[0].second.assetSymbol)
        assertEquals(2680.0, restored[0].second.takeProfit!!, 1e-6)
        assertEquals("BTCUSD", restored[1].second.assetSymbol)

        val novOnly = AnalyticsEngine.filterByMonth(trades, 2026, Calendar.NOVEMBER)
        assertEquals(1, novOnly.size)
        assertEquals("XAUUSD", novOnly.first().assetSymbol)
    }
}
