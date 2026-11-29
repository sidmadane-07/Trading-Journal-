package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.R
import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculator
import com.example.model.DashboardStats
import com.example.model.Trade
import com.example.model.TradeOutcome
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Generates luxury dark-navy & metallic-gold multi-page Monthly Trading Journal PDF reports.
 * Never includes commission or swap charges.
 */
object MonthlyPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points (72 DPI)
    private const val PAGE_HEIGHT = 842 // A4 height in points (72 DPI)
    private const val MARGIN = 32f

    // Luxury Dark Navy & Gold Palette
    private val COLOR_BG = Color.rgb(7, 11, 22)
    private val COLOR_CARD = Color.rgb(16, 26, 48)
    private val COLOR_CARD_ALT = Color.rgb(21, 34, 62)
    private val COLOR_GOLD = Color.rgb(212, 175, 55)
    private val COLOR_GOLD_LIGHT = Color.rgb(243, 214, 123)
    private val COLOR_WHITE = Color.rgb(248, 250, 252)
    private val COLOR_GREY = Color.rgb(176, 190, 212)
    private val COLOR_GREEN = Color.rgb(16, 212, 132)
    private val COLOR_RED = Color.rgb(242, 72, 91)
    private val COLOR_SLATE = Color.rgb(148, 163, 184)
    private val COLOR_BORDER = Color.argb(95, 212, 175, 55)

    fun generateMonthlyReport(
        context: Context,
        allTrades: List<Trade>,
        year: Int,
        monthZeroBased: Int
    ): File {
        val monthTrades = AnalyticsEngine.filterByMonth(allTrades, year, monthZeroBased)
        val stats = AnalyticsEngine.computeStats(monthTrades)

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthYearLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
        val fileTag = SimpleDateFormat("yyyy_MM", Locale.US).format(cal.time)
        val generatedDateStr = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US).format(Date())

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_gold_edge_logo)
        }.getOrNull()

        // Paginate detailed trade history (up to 24 rows per page)
        val rowsPerPage = 24
        val historyChunks = if (monthTrades.isEmpty()) {
            listOf(emptyList())
        } else {
            monthTrades.chunked(rowsPerPage)
        }
        val totalPages = 1 + historyChunks.size + 1

        val document = PdfDocument()
        var currentPageNum = 1

        try {
            // PAGE 1: Monthly Overview
            run {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create()
                val page = document.startPage(pageInfo)
                drawOverviewPage(
                    canvas = page.canvas,
                    logo = logoBitmap,
                    monthYearLabel = monthYearLabel,
                    generatedDate = generatedDateStr,
                    stats = stats,
                    pageNum = currentPageNum,
                    totalPages = totalPages
                )
                document.finishPage(page)
                currentPageNum++
            }

            // PAGE 2+: Detailed Trade History
            historyChunks.forEachIndexed { chunkIdx, chunk ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create()
                val page = document.startPage(pageInfo)
                drawTradeHistoryPage(
                    canvas = page.canvas,
                    logo = logoBitmap,
                    monthYearLabel = monthYearLabel,
                    generatedDate = generatedDateStr,
                    trades = chunk,
                    chunkIndex = chunkIdx,
                    totalChunks = historyChunks.size,
                    pageNum = currentPageNum,
                    totalPages = totalPages
                )
                document.finishPage(page)
                currentPageNum++
            }

            // FINAL PAGE: Performance Analysis
            run {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create()
                val page = document.startPage(pageInfo)
                drawPerformanceAnalysisPage(
                    canvas = page.canvas,
                    logo = logoBitmap,
                    monthYearLabel = monthYearLabel,
                    generatedDate = generatedDateStr,
                    stats = stats,
                    pageNum = currentPageNum,
                    totalPages = totalPages
                )
                document.finishPage(page)
            }

            val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
            val outFile = File(reportsDir, "GOLD_EDGE_Report_${fileTag}.pdf")
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
            return outFile
        } finally {
            document.close()
            logoBitmap?.recycle()
        }
    }

    fun renderPdfPagesToBitmaps(file: File, maxWidthPx: Int = 1080): List<Bitmap> {
        if (!file.exists()) return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = maxWidthPx.toFloat() / page.width.toFloat()
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(COLOR_BG)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bitmap)
                    }
                }
            }
        }
        return bitmaps
    }

    private fun drawPageBase(
        canvas: Canvas,
        logo: Bitmap?,
        sectionTitle: String,
        monthYearLabel: String,
        generatedDate: String,
        pageNum: Int,
        totalPages: Int
    ): Float {
        val bgPaint = Paint().apply { color = COLOR_BG }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Top gold accent bar
        val goldPaint = Paint().apply { color = COLOR_GOLD }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 5f, goldPaint)

        // Brand Header
        var textStartX = MARGIN
        if (logo != null) {
            val destRect = Rect(MARGIN.toInt(), 22, (MARGIN + 42).toInt(), 64)
            canvas.drawBitmap(logo, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
            textStartX = MARGIN + 52f
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD_LIGHT
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GREY
            textSize = 9f
            letterSpacing = 0.08f
        }
        canvas.drawText("GOLD EDGE", textStartX, 41f, brandPaint)
        canvas.drawText("PRO TRADING JOURNAL • MONTHLY REPORT", textStartX, 55f, subPaint)

        // Right-aligned Month & Section badge
        val rightMonthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val rightSectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(monthYearLabel.uppercase(Locale.US), PAGE_WIDTH - MARGIN, 40f, rightMonthPaint)
        canvas.drawText(sectionTitle.uppercase(Locale.US), PAGE_WIDTH - MARGIN, 55f, rightSectionPaint)

        // Divider line
        val dividerPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN, 74f, PAGE_WIDTH - MARGIN, 74f, dividerPaint)

        // Footer
        val footerY = PAGE_HEIGHT - 22f
        canvas.drawLine(MARGIN, footerY - 14f, PAGE_WIDTH - MARGIN, footerY - 14f, dividerPaint)
        val footerLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            textSize = 8.5f
        }
        val footerRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Generated: $generatedDate  •  Gross P/L Only (No Commissions/Swaps)", MARGIN, footerY, footerLeftPaint)
        canvas.drawText("Page $pageNum of $totalPages", PAGE_WIDTH - MARGIN, footerY, footerRightPaint)

        return 92f
    }

    private fun drawOverviewPage(
        canvas: Canvas,
        logo: Bitmap?,
        monthYearLabel: String,
        generatedDate: String,
        stats: DashboardStats,
        pageNum: Int,
        totalPages: Int
    ) {
        var y = drawPageBase(
            canvas, logo, "Page 1 • Monthly Overview", monthYearLabel, generatedDate, pageNum, totalPages
        )

        // Hero Net P/L Banner Card
        val heroRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 106f)
        drawGlassBox(canvas, heroRect, COLOR_CARD)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GREY
            textSize = 10f
            letterSpacing = 0.08f
        }
        val netValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                stats.netProfitLoss > 0.004 -> COLOR_GREEN
                stats.netProfitLoss < -0.004 -> COLOR_RED
                else -> COLOR_WHITE
            }
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("NET GROSS PROFIT / LOSS ($monthYearLabel)", MARGIN + 20f, y + 28f, labelPaint)
        canvas.drawText(TradeCalculator.formatSignedMoney(stats.netProfitLoss), MARGIN + 20f, y + 68f, netValuePaint)

        val subHeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD_LIGHT
            textSize = 10f
        }
        val summaryLine = "Win Rate: ${TradeCalculator.formatNumber(stats.winRate, 1)}%   •   " +
            "Avg R:R: ${TradeCalculator.formatRiskReward(stats.averageRiskReward)}   •   " +
            "Trades: ${stats.totalTrades}"
        canvas.drawText(summaryLine, MARGIN + 20f, y + 92f, subHeroPaint)

        y += 124f

        // 3x3 KPI Grid covering every required Overview metric
        val gap = 12f
        val cardW = (PAGE_WIDTH - 2 * MARGIN - 2 * gap) / 3f
        val cardH = 76f

        val kpis = listOf(
            Triple("TOTAL TRADES", "${stats.totalTrades}", COLOR_WHITE),
            Triple("WINNING TRADES", "${stats.winningTrades}", COLOR_GREEN),
            Triple("LOSING TRADES", "${stats.losingTrades}", COLOR_RED),
            Triple("BREAKEVEN TRADES", "${stats.breakevenTrades}", COLOR_SLATE),
            Triple("WIN RATE", "${TradeCalculator.formatNumber(stats.winRate, 1)}%", COLOR_GOLD_LIGHT),
            Triple("AVG RISK-REWARD", TradeCalculator.formatRiskReward(stats.averageRiskReward), COLOR_GOLD_LIGHT),
            Triple("TOTAL GROSS PROFIT", TradeCalculator.formatSignedMoney(stats.totalGrossProfit), COLOR_GREEN),
            Triple("TOTAL GROSS LOSS", TradeCalculator.formatSignedMoney(-stats.totalGrossLoss), COLOR_RED),
            Triple("AVG DURATION", TradeCalculator.formatDuration(stats.averageDurationMinutes.toLong()), COLOR_WHITE)
        )

        kpis.forEachIndexed { idx, (title, value, color) ->
            val col = idx % 3
            val row = idx / 3
            val left = MARGIN + col * (cardW + gap)
            val top = y + row * (cardH + gap)
            val rect = RectF(left, top, left + cardW, top + cardH)
            drawGlassBox(canvas, rect, COLOR_CARD)

            val kTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = COLOR_GREY
                textSize = 8.5f
                letterSpacing = 0.06f
            }
            val kVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = 18f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(title, left + 14f, top + 24f, kTitle)
            canvas.drawText(value, left + 14f, top + 54f, kVal)
        }

        y += 3 * (cardH + gap) + 14f

        // Executive Summary Box
        val summaryRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 170f)
        drawGlassBox(canvas, summaryRect, COLOR_CARD_ALT)
        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GREY
            textSize = 9.5f
        }

        canvas.drawText("MONTHLY EXECUTIVE HIGHLIGHTS", MARGIN + 18f, y + 26f, secTitlePaint)

        val bestStr = stats.bestTrade?.let {
            "${it.assetSymbol} (${it.direction}) • ${TradeCalculator.formatSignedMoney(it.grossProfitLoss, it.quoteCurrency, it.monetaryPnlAvailable)}"
        } ?: "No trades recorded"
        val worstStr = stats.worstTrade?.let {
            "${it.assetSymbol} (${it.direction}) • ${TradeCalculator.formatSignedMoney(it.grossProfitLoss, it.quoteCurrency, it.monetaryPnlAvailable)}"
        } ?: "No trades recorded"
        val topAssetStr = stats.mostProfitableAsset?.let {
            "${it.symbol} (${it.tradeCount} trades • ${TradeCalculator.formatSignedMoney(it.netPnl, it.quoteCurrency, it.monetaryAvailable)})"
        } ?: "N/A"

        canvas.drawText("Best Trade:", MARGIN + 18f, y + 54f, mutedPaint)
        canvas.drawText(bestStr, MARGIN + 130f, y + 54f, Paint(bodyPaint).apply { color = COLOR_GREEN })

        canvas.drawText("Worst Trade:", MARGIN + 18f, y + 78f, mutedPaint)
        canvas.drawText(worstStr, MARGIN + 130f, y + 78f, Paint(bodyPaint).apply { color = COLOR_RED })

        canvas.drawText("Top Performing Asset:", MARGIN + 18f, y + 102f, mutedPaint)
        canvas.drawText(topAssetStr, MARGIN + 130f, y + 102f, Paint(bodyPaint).apply { color = COLOR_GOLD_LIGHT })

        canvas.drawText("Active Trading Days:", MARGIN + 18f, y + 126f, mutedPaint)
        canvas.drawText("${stats.totalTradingDays} days", MARGIN + 130f, y + 126f, bodyPaint)

        val noteText = if (stats.hasNonUsdTrades) {
            "Note: Cross-currency / price-movement-only trades are listed individually in Page 2 without distorting USD totals."
        } else {
            "All P/L figures reflect gross instrument contract calculations without brokerage commissions or swap charges."
        }
        canvas.drawText(noteText, MARGIN + 18f, y + 152f, Paint(mutedPaint).apply { textSize = 8.5f })
    }

    private fun drawTradeHistoryPage(
        canvas: Canvas,
        logo: Bitmap?,
        monthYearLabel: String,
        generatedDate: String,
        trades: List<Trade>,
        chunkIndex: Int,
        totalChunks: Int,
        pageNum: Int,
        totalPages: Int
    ) {
        val subtitle = if (totalChunks > 1) {
            "Detailed Trade History (${chunkIndex + 1}/$totalChunks)"
        } else {
            "Page 2 • Detailed Trade History"
        }
        var y = drawPageBase(canvas, logo, subtitle, monthYearLabel, generatedDate, pageNum, totalPages)

        val headers = listOf("Date", "Asset", "Dir", "Entry", "Exit", "Stop-Loss", "Result", "P/L", "R:R", "Dur")
        val colWidths = floatArrayOf(48f, 52f, 34f, 56f, 56f, 56f, 56f, 75f, 44f, 54f)
        val totalTableW = colWidths.sum()

        // Table Header Bar
        val headerRect = RectF(MARGIN, y, MARGIN + totalTableW, y + 24f)
        canvas.drawRoundRect(headerRect, 6f, 6f, Paint().apply { color = COLOR_CARD_ALT })

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD_LIGHT
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var x = MARGIN + 4f
        headers.forEachIndexed { idx, title ->
            canvas.drawText(title, x, y + 15f, headerPaint)
            x += colWidths[idx]
        }
        y += 28f

        if (trades.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GREY
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No trades recorded for $monthYearLabel.", PAGE_WIDTH / 2f, y + 60f, emptyPaint)
            return
        }

        val dateFmt = SimpleDateFormat("MM/dd", Locale.US)
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        trades.forEachIndexed { rowIdx, trade ->
            val rowH = 26f
            val rowRect = RectF(MARGIN, y, MARGIN + totalTableW, y + rowH)
            val rowBg = if (rowIdx % 2 == 0) COLOR_CARD else Color.rgb(12, 19, 36)
            canvas.drawRect(rowRect, Paint().apply { color = rowBg })

            val outcomeColor = when (trade.outcomeEnum()) {
                TradeOutcome.PROFIT -> COLOR_GREEN
                TradeOutcome.LOSS -> COLOR_RED
                TradeOutcome.BREAKEVEN -> COLOR_SLATE
            }

            val pnlText = if (trade.monetaryPnlAvailable) {
                TradeCalculator.formatSignedMoney(trade.grossProfitLoss, trade.quoteCurrency, true)
            } else {
                TradeCalculator.formatSignedPriceDiff(trade.priceDifference, trade.assetSymbol)
            }

            val cells = listOf(
                dateFmt.format(Date(trade.tradeDateEpochMs)),
                trade.assetSymbol.take(8),
                trade.direction,
                TradeCalculator.formatPrice(trade.entryPrice, trade.assetSymbol),
                TradeCalculator.formatPrice(trade.exitPrice, trade.assetSymbol),
                TradeCalculator.formatPrice(trade.stopLoss, trade.assetSymbol),
                trade.outcome.take(7),
                pnlText,
                TradeCalculator.formatRiskReward(trade.riskRewardRatio),
                TradeCalculator.formatDuration(trade.durationMinutes)
            )

            var cx = MARGIN + 4f
            cells.forEachIndexed { colIdx, text ->
                val p = Paint(cellPaint).apply {
                    color = when (colIdx) {
                        1 -> COLOR_GOLD_LIGHT
                        2 -> if (trade.direction == "BUY") COLOR_GREEN else COLOR_RED
                        6, 7 -> outcomeColor
                        else -> COLOR_WHITE
                    }
                    if (colIdx == 1 || colIdx == 7) {
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                }
                canvas.drawText(text, cx, y + 16f, p)
                cx += colWidths[colIdx]
            }

            // Row separator
            canvas.drawLine(MARGIN, y + rowH, MARGIN + totalTableW, y + rowH, Paint().apply {
                color = Color.argb(40, 148, 163, 184)
                strokeWidth = 0.6f
            })
            y += rowH
        }
    }

    private fun drawPerformanceAnalysisPage(
        canvas: Canvas,
        logo: Bitmap?,
        monthYearLabel: String,
        generatedDate: String,
        stats: DashboardStats,
        pageNum: Int,
        totalPages: Int
    ) {
        var y = drawPageBase(
            canvas, logo, "Page $pageNum • Performance Analysis", monthYearLabel, generatedDate, pageNum, totalPages
        )

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val smallGrey = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GREY
            textSize = 8.5f
        }
        val monoWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // 1. Profit vs Loss Visual Chart Card
        val pnlChartRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 122f)
        drawGlassBox(canvas, pnlChartRect, COLOR_CARD)
        canvas.drawText("PROFIT VS LOSS BREAKDOWN", MARGIN + 16f, y + 22f, secPaint)

        val maxBarVal = max(stats.totalGrossProfit, stats.totalGrossLoss).coerceAtLeast(1.0)
        val barAreaLeft = MARGIN + 125f
        val barAreaMaxW = (PAGE_WIDTH - MARGIN - 110f) - barAreaLeft

        // Profit bar
        val profitW = ((stats.totalGrossProfit / maxBarVal) * barAreaMaxW).toFloat().coerceAtLeast(4f)
        canvas.drawText("Gross Profit (${stats.winningTrades}W)", MARGIN + 16f, y + 54f, smallGrey)
        canvas.drawRoundRect(
            RectF(barAreaLeft, y + 42f, barAreaLeft + profitW, y + 58f),
            4f, 4f, Paint().apply { color = COLOR_GREEN }
        )
        canvas.drawText(
            TradeCalculator.formatSignedMoney(stats.totalGrossProfit),
            PAGE_WIDTH - MARGIN - 16f,
            y + 54f,
            Paint(monoWhite).apply { color = COLOR_GREEN; textAlign = Paint.Align.RIGHT }
        )

        // Loss bar
        val lossW = ((stats.totalGrossLoss / maxBarVal) * barAreaMaxW).toFloat().coerceAtLeast(4f)
        canvas.drawText("Gross Loss (${stats.losingTrades}L)", MARGIN + 16f, y + 84f, smallGrey)
        canvas.drawRoundRect(
            RectF(barAreaLeft, y + 72f, barAreaLeft + lossW, y + 88f),
            4f, 4f, Paint().apply { color = COLOR_RED }
        )
        canvas.drawText(
            TradeCalculator.formatSignedMoney(-stats.totalGrossLoss),
            PAGE_WIDTH - MARGIN - 16f,
            y + 84f,
            Paint(monoWhite).apply { color = COLOR_RED; textAlign = Paint.Align.RIGHT }
        )

        // Win rate progress bar
        val totalBarW = PAGE_WIDTH - 2 * MARGIN - 32f
        val winFrac = (stats.winRate / 100.0).toFloat().coerceIn(0f, 1f)
        canvas.drawRoundRect(
            RectF(MARGIN + 16f, y + 102f, MARGIN + 16f + totalBarW, y + 110f),
            4f, 4f, Paint().apply { color = COLOR_RED }
        )
        if (winFrac > 0f) {
            canvas.drawRoundRect(
                RectF(MARGIN + 16f, y + 102f, MARGIN + 16f + totalBarW * winFrac, y + 110f),
                4f, 4f, Paint().apply { color = COLOR_GREEN }
            )
        }
        y += 136f

        // 2. Daily Performance Bar Chart
        val dailyRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 170f)
        drawGlassBox(canvas, dailyRect, COLOR_CARD)
        canvas.drawText("DAILY PERFORMANCE CHART", MARGIN + 16f, y + 22f, secPaint)

        val dailyPoints = stats.dailySeries.takeLast(14)
        if (dailyPoints.isEmpty()) {
            canvas.drawText("No daily P/L data for this period.", MARGIN + 16f, y + 90f, smallGrey)
        } else {
            val chartTop = y + 36f
            val chartBottom = y + 144f
            val zeroY = (chartTop + chartBottom) / 2f
            val maxDaily = dailyPoints.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)
            val usableW = PAGE_WIDTH - 2 * MARGIN - 36f
            val slotW = usableW / dailyPoints.size.coerceAtLeast(1)
            val barW = (slotW * 0.58f).coerceAtMost(26f)

            // Zero baseline
            canvas.drawLine(MARGIN + 18f, zeroY, PAGE_WIDTH - MARGIN - 18f, zeroY, Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 1f
            })

            val dayLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_GREY
                textSize = 7f
                textAlign = Paint.Align.CENTER
            }
            dailyPoints.forEachIndexed { i, pt ->
                val centerX = MARGIN + 18f + slotW * i + slotW / 2f
                val barH = ((abs(pt.netPnl) / maxDaily) * ((chartBottom - chartTop) / 2f - 8f)).toFloat()
                    .coerceAtLeast(3f)
                val barRect = if (pt.netPnl >= 0.0) {
                    RectF(centerX - barW / 2f, zeroY - barH, centerX + barW / 2f, zeroY)
                } else {
                    RectF(centerX - barW / 2f, zeroY, centerX + barW / 2f, zeroY + barH)
                }
                canvas.drawRoundRect(barRect, 3f, 3f, Paint().apply {
                    color = if (pt.netPnl >= 0.0) COLOR_GREEN else COLOR_RED
                })
                canvas.drawText(pt.dayLabel.takeLast(2), centerX, chartBottom + 14f, dayLabelPaint)
            }
        }
        y += 184f

        // 3. Asset-wise Performance
        val assetRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 178f)
        drawGlassBox(canvas, assetRect, COLOR_CARD)
        canvas.drawText("ASSET-WISE PERFORMANCE", MARGIN + 16f, y + 22f, secPaint)

        val topAssets = stats.assetBreakdown.take(5)
        if (topAssets.isEmpty()) {
            canvas.drawText("No asset performance records.", MARGIN + 16f, y + 60f, smallGrey)
        } else {
            var ay = y + 46f
            val maxAssetAbs = topAssets.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)
            topAssets.forEach { asset ->
                canvas.drawText(
                    "${asset.symbol} (${asset.tradeCount}T • ${TradeCalculator.formatNumber(asset.winRate, 0)}%W)",
                    MARGIN + 16f,
                    ay,
                    Paint(monoWhite).apply { textSize = 8.5f; color = COLOR_GOLD_LIGHT }
                )
                val bLeft = MARGIN + 165f
                val bMaxW = PAGE_WIDTH - MARGIN - 115f - bLeft
                val bw = ((abs(asset.netPnl) / maxAssetAbs) * bMaxW).toFloat().coerceAtLeast(6f)
                canvas.drawRoundRect(
                    RectF(bLeft, ay - 9f, bLeft + bw, ay + 2f),
                    3f, 3f,
                    Paint().apply { color = if (asset.netPnl >= 0.0) COLOR_GREEN else COLOR_RED }
                )
                canvas.drawText(
                    TradeCalculator.formatSignedMoney(asset.netPnl, asset.quoteCurrency, asset.monetaryAvailable),
                    PAGE_WIDTH - MARGIN - 16f,
                    ay,
                    Paint(monoWhite).apply {
                        textSize = 8.5f
                        textAlign = Paint.Align.RIGHT
                        color = if (asset.netPnl >= 0.0) COLOR_GREEN else COLOR_RED
                    }
                )
                ay += 26f
            }
        }
        y += 192f

        // 4. Key Trade Extremes & Overall Trading Performance
        val bottomRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 46f)
        drawGlassBox(canvas, bottomRect, COLOR_CARD_ALT)
        canvas.drawText("OVERALL TRADING PERFORMANCE", MARGIN + 16f, y + 22f, secPaint)

        val col2X = PAGE_WIDTH / 2f + 10f
        val bestLabel = stats.bestTrade?.let {
            "${it.assetSymbol} ${TradeCalculator.formatSignedMoney(it.grossProfitLoss, it.quoteCurrency, it.monetaryPnlAvailable)}"
        } ?: "—"
        val worstLabel = stats.worstTrade?.let {
            "${it.assetSymbol} ${TradeCalculator.formatSignedMoney(it.grossProfitLoss, it.quoteCurrency, it.monetaryPnlAvailable)}"
        } ?: "—"

        canvas.drawText("Best Trade", MARGIN + 16f, y + 46f, smallGrey)
        canvas.drawText(bestLabel, MARGIN + 16f, y + 62f, Paint(monoWhite).apply { color = COLOR_GREEN })

        canvas.drawText("Worst Trade", col2X, y + 46f, smallGrey)
        canvas.drawText(worstLabel, col2X, y + 62f, Paint(monoWhite).apply { color = COLOR_RED })

        canvas.drawText("Average Trade Duration", MARGIN + 16f, y + 88f, smallGrey)
        canvas.drawText(TradeCalculator.formatDuration(stats.averageDurationMinutes.toLong()), MARGIN + 16f, y + 104f, monoWhite)

        val rating = when {
            stats.totalTrades == 0 -> "No Activity"
            stats.netProfitLoss > 0 && stats.winRate >= 50.0 -> "Strong Profitable Month"
            stats.netProfitLoss > 0 -> "Net Profitable (Positive R:R Edge)"
            stats.netProfitLoss == 0.0 -> "Breakeven Month"
            else -> "Drawdown — Review Risk Discipline"
        }
        canvas.drawText("Performance Rating", col2X, y + 88f, smallGrey)
        canvas.drawText(rating, col2X, y + 104f, Paint(monoWhite).apply { color = COLOR_GOLD_LIGHT })
    }

    private fun drawGlassBox(canvas: Canvas, rect: RectF, fillColor: Int) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
        canvas.drawRoundRect(rect, 10f, 10f, borderPaint)
    }
}
