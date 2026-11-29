package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupSerializer
import com.example.data.ReportPreferences
import com.example.data.TradeRepository
import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculationResult
import com.example.domain.TradeCalculator
import com.example.model.AssetCategory
import com.example.model.DashboardStats
import com.example.model.DateFilterOption
import com.example.model.InstrumentCatalog
import com.example.model.Trade
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import com.example.model.UiState
import com.example.pdf.MonthlyPdfGenerator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class TradeFormState(
    val editingTradeId: String? = null,
    val pendingClientTradeId: String = TradeRepository.generateTradeId(),
    val selectedCategory: AssetCategory = AssetCategory.COMMODITIES,
    val selectedSymbol: String = "XAUUSD",
    val isCustomSymbol: Boolean = false,
    val customSymbolText: String = "",
    val customMultiplierText: String = "",
    val direction: TradeDirection = TradeDirection.BUY,
    val tradeDateEpochMs: Long = System.currentTimeMillis(),
    val entryPriceText: String = "",
    val exitPriceText: String = "",
    val stopLossText: String = "",
    val takeProfitText: String = "",
    val positionSizeText: String = "0.10",
    val selectedOutcome: TradeOutcome = TradeOutcome.PROFIT,
    val outcomeManuallyChosen: Boolean = false,
    val durationHoursText: String = "0",
    val durationMinutesText: String = "30",
    val showCompletionStep: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val activeSymbol: String
        get() = if (isCustomSymbol) customSymbolText.trim().uppercase(Locale.US) else selectedSymbol

    val calculation: TradeCalculationResult
        get() = TradeCalculator.calculate(
            symbol = activeSymbol,
            direction = direction,
            entryPrice = entryPriceText.trim().toDoubleOrNull(),
            exitPrice = exitPriceText.trim().toDoubleOrNull(),
            stopLoss = stopLossText.trim().toDoubleOrNull(),
            takeProfit = takeProfitText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
            positionSize = positionSizeText.trim().toDoubleOrNull(),
            customMultiplier = customMultiplierText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        )

    val outcomeMismatchWarning: Boolean
        get() = calculation.isValid && selectedOutcome != calculation.calculatedOutcome
}

data class HistoryFilterState(
    val searchQuery: String = "",
    val assetFilter: String? = null,
    val directionFilter: TradeDirection? = null,
    val outcomeFilter: TradeOutcome? = null,
    val dateFilter: DateFilterOption = DateFilterOption.ALL,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null
)

data class ReportUiState(
    val selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val selectedMonthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH),
    val isGenerating: Boolean = false,
    val generatedPdfFile: File? = null,
    val generatedForLabel: String = "",
    val previewPages: List<Bitmap> = emptyList(),
    val showPreviewDialog: Boolean = false,
    val autoReportBannerText: String? = null,
    val autoReportYear: Int? = null,
    val autoReportMonth: Int? = null
)

class TradingJournalViewModel(
    private val repository: TradeRepository,
    private val reportPreferences: ReportPreferences,
    private val currentUserId: String
) : ViewModel() {

    val tradesState: StateFlow<UiState<List<Trade>>> = repository.observeTrades(currentUserId)
        .map<List<Trade>, UiState<List<Trade>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing trades", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load trading journal."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _dashboardDateFilter = MutableStateFlow(DateFilterOption.THIS_MONTH)
    val dashboardDateFilter: StateFlow<DateFilterOption> = _dashboardDateFilter.asStateFlow()

    private val _dashboardCustomRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    val dashboardCustomRange: StateFlow<Pair<Long?, Long?>> = _dashboardCustomRange.asStateFlow()

    val dashboardStats: StateFlow<DashboardStats> = combine(
        tradesState,
        _dashboardDateFilter,
        _dashboardCustomRange
    ) { state, filter, range ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        val filtered = AnalyticsEngine.filterByDate(list, filter, range.first, range.second)
        AnalyticsEngine.computeStats(filtered)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardStats()
    )

    val allTimeStats: StateFlow<DashboardStats> = tradesState
        .map { state ->
            val list = (state as? UiState.Success)?.data.orEmpty()
            AnalyticsEngine.computeStats(list)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardStats()
        )

    private val _historyFilter = MutableStateFlow(HistoryFilterState())
    val historyFilter: StateFlow<HistoryFilterState> = _historyFilter.asStateFlow()

    val filteredHistoryTrades: StateFlow<List<Trade>> = combine(
        tradesState,
        _historyFilter
    ) { state, filter ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        val dateScoped = AnalyticsEngine.filterByDate(
            trades = all,
            option = filter.dateFilter,
            customStartMs = filter.customStartMs,
            customEndMs = filter.customEndMs
        )
        val q = filter.searchQuery.trim().lowercase(Locale.US)
        dateScoped.filter { trade ->
            val matchesQuery = q.isEmpty() ||
                trade.assetSymbol.lowercase(Locale.US).contains(q) ||
                trade.assetCategory.lowercase(Locale.US).contains(q) ||
                trade.direction.lowercase(Locale.US).contains(q) ||
                trade.outcome.lowercase(Locale.US).contains(q)
            val matchesAsset = filter.assetFilter == null ||
                trade.assetSymbol.equals(filter.assetFilter, ignoreCase = true)
            val matchesDir = filter.directionFilter == null ||
                trade.directionEnum() == filter.directionFilter
            val matchesOutcome = filter.outcomeFilter == null ||
                trade.outcomeEnum() == filter.outcomeFilter
            matchesQuery && matchesAsset && matchesDir && matchesOutcome
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val _formState = MutableStateFlow(TradeFormState())
    val formState: StateFlow<TradeFormState> = _formState.asStateFlow()

    private val _reportState = MutableStateFlow(ReportUiState())
    val reportState: StateFlow<ReportUiState> = _reportState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    // --- Dashboard Filter Controls ---

    fun setDashboardDateFilter(option: DateFilterOption) {
        _dashboardDateFilter.value = option
    }

    fun setDashboardCustomRange(startMs: Long, endMs: Long) {
        _dashboardCustomRange.value = startMs to endMs
        _dashboardDateFilter.value = DateFilterOption.CUSTOM
    }

    // --- Trade History Filter Controls ---

    fun updateHistorySearch(query: String) {
        _historyFilter.update { it.copy(searchQuery = query) }
    }

    fun updateHistoryAssetFilter(symbol: String?) {
        _historyFilter.update { it.copy(assetFilter = symbol) }
    }

    fun updateHistoryDirectionFilter(direction: TradeDirection?) {
        _historyFilter.update { it.copy(directionFilter = direction) }
    }

    fun updateHistoryOutcomeFilter(outcome: TradeOutcome?) {
        _historyFilter.update { it.copy(outcomeFilter = outcome) }
    }

    fun updateHistoryDateFilter(option: DateFilterOption) {
        _historyFilter.update { it.copy(dateFilter = option) }
    }

    fun updateHistoryCustomDateRange(startMs: Long, endMs: Long) {
        _historyFilter.update {
            it.copy(
                dateFilter = DateFilterOption.CUSTOM,
                customStartMs = startMs,
                customEndMs = endMs
            )
        }
    }

    fun clearHistoryFilters() {
        _historyFilter.value = HistoryFilterState()
    }

    // --- Trade Form Controls ---

    fun startNewTrade() {
        _formState.value = TradeFormState(
            pendingClientTradeId = TradeRepository.generateTradeId(),
            tradeDateEpochMs = System.currentTimeMillis()
        )
    }

    fun startEditTrade(trade: Trade) {
        val known = InstrumentCatalog.findBySymbol(trade.assetSymbol)
        val hours = (trade.durationMinutes / 60L).toString()
        val mins = (trade.durationMinutes % 60L).toString()
        val showCustomMult = trade.calculationModeEnum().name == "CUSTOM_MULTIPLIER"
        _formState.value = TradeFormState(
            editingTradeId = trade.id,
            pendingClientTradeId = trade.id,
            selectedCategory = trade.categoryEnum(),
            selectedSymbol = known?.symbol ?: trade.assetSymbol,
            isCustomSymbol = known == null,
            customSymbolText = if (known == null) trade.assetSymbol else "",
            customMultiplierText = if (showCustomMult && trade.contractMultiplier > 0.0) {
                trade.contractMultiplier.toString()
            } else "",
            direction = trade.directionEnum(),
            tradeDateEpochMs = trade.tradeDateEpochMs,
            entryPriceText = trade.entryPrice.toString(),
            exitPriceText = trade.exitPrice.toString(),
            stopLossText = trade.stopLoss.toString(),
            takeProfitText = trade.takeProfit?.toString() ?: "",
            positionSizeText = trade.positionSize.toString(),
            selectedOutcome = trade.outcomeEnum(),
            outcomeManuallyChosen = true,
            durationHoursText = hours,
            durationMinutesText = mins,
            showCompletionStep = false,
            isSaving = false,
            errorMessage = null
        )
    }

    fun selectCategory(category: AssetCategory) {
        val firstInCat = InstrumentCatalog.byCategory(category).firstOrNull()
        _formState.update { state ->
            if (category == AssetCategory.CUSTOM) {
                state.copy(
                    selectedCategory = category,
                    isCustomSymbol = true,
                    errorMessage = null
                )
            } else {
                state.copy(
                    selectedCategory = category,
                    isCustomSymbol = false,
                    selectedSymbol = firstInCat?.symbol ?: state.selectedSymbol,
                    customMultiplierText = "",
                    errorMessage = null
                )
            }
        }
    }

    fun selectSymbol(symbol: String, isCustom: Boolean) {
        _formState.update { state ->
            state.copy(
                selectedSymbol = symbol,
                isCustomSymbol = isCustom,
                customMultiplierText = if (isCustom) state.customMultiplierText else "",
                errorMessage = null
            )
        }
    }

    fun updateCustomSymbol(text: String) {
        _formState.update { it.copy(customSymbolText = text.uppercase(Locale.US).take(24), errorMessage = null) }
    }

    fun updateCustomMultiplier(text: String) {
        _formState.update { it.copy(customMultiplierText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updateDirection(direction: TradeDirection) {
        _formState.update { it.copy(direction = direction, errorMessage = null) }
    }

    fun updateTradeDate(epochMs: Long) {
        _formState.update { it.copy(tradeDateEpochMs = epochMs, errorMessage = null) }
    }

    fun updateEntryPrice(text: String) {
        _formState.update { it.copy(entryPriceText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updateExitPrice(text: String) {
        _formState.update { it.copy(exitPriceText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updateStopLoss(text: String) {
        _formState.update { it.copy(stopLossText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updateTakeProfit(text: String) {
        _formState.update { it.copy(takeProfitText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updatePositionSize(text: String) {
        _formState.update { it.copy(positionSizeText = sanitizeDecimalInput(text), errorMessage = null) }
    }

    fun updateOutcome(outcome: TradeOutcome) {
        _formState.update { it.copy(selectedOutcome = outcome, outcomeManuallyChosen = true, errorMessage = null) }
    }

    fun updateDurationHours(text: String) {
        val clean = text.filter { it.isDigit() }.take(4)
        _formState.update { it.copy(durationHoursText = clean, errorMessage = null) }
    }

    fun updateDurationMinutes(text: String) {
        val clean = text.filter { it.isDigit() }.take(3)
        _formState.update { it.copy(durationMinutesText = clean, errorMessage = null) }
    }

    fun proceedToCompletionStep() {
        val state = _formState.value
        val calc = state.calculation
        if (!calc.isValid) {
            _formState.update { it.copy(errorMessage = calc.validationError ?: "Please check trade inputs.") }
            return
        }
        val initialOutcome = if (state.outcomeManuallyChosen) state.selectedOutcome else calc.calculatedOutcome
        _formState.update {
            it.copy(
                selectedOutcome = initialOutcome,
                showCompletionStep = true,
                errorMessage = null
            )
        }
    }

    fun backFromCompletionStep() {
        _formState.update { it.copy(showCompletionStep = false, errorMessage = null) }
    }

    fun saveTrade(onSaved: () -> Unit) {
        val state = _formState.value
        if (state.isSaving) return

        val calc = state.calculation
        if (!calc.isValid) {
            _formState.update { it.copy(errorMessage = calc.validationError ?: "Invalid trade parameters.") }
            return
        }

        val hours = state.durationHoursText.toLongOrNull() ?: 0L
        val mins = state.durationMinutesText.toLongOrNull() ?: 0L
        val totalMinutes = (hours * 60L + mins).coerceAtLeast(0L)

        val resolvedCategory = TradeCalculator.resolveCategory(state.activeSymbol, state.selectedCategory)
        val trade = Trade(
            id = state.editingTradeId ?: "",
            userId = currentUserId,
            tradeDateEpochMs = state.tradeDateEpochMs,
            assetSymbol = state.activeSymbol,
            assetCategory = resolvedCategory.name,
            direction = state.direction.name,
            entryPrice = state.entryPriceText.trim().toDouble(),
            exitPrice = state.exitPriceText.trim().toDouble(),
            stopLoss = state.stopLossText.trim().toDouble(),
            takeProfit = state.takeProfitText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
            positionSize = state.positionSizeText.trim().toDouble(),
            contractMultiplier = calc.contractMultiplier,
            instrumentSpec = calc.instrumentSpecLabel,
            calculationMode = calc.calculationMode.name,
            quoteCurrency = calc.quoteCurrency,
            outcome = state.selectedOutcome.name,
            durationMinutes = totalMinutes,
            priceDifference = calc.priceDifference,
            riskDistance = calc.riskDistance,
            riskRewardRatio = calc.actualRiskRewardRatio,
            grossProfitLoss = calc.grossProfitLoss,
            monetaryPnlAvailable = calc.monetaryPnlAvailable
        )

        _formState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val result = if (state.editingTradeId != null) {
                repository.updateTrade(state.editingTradeId, trade)
            } else {
                repository.createTrade(trade, state.pendingClientTradeId).map { }
            }

            result.fold(
                onSuccess = {
                    val verb = if (state.editingTradeId != null) "updated" else "saved"
                    startNewTrade()
                    _snackbarMessage.value = "${trade.assetSymbol} trade $verb successfully."
                    onSaved()
                },
                onFailure = { err ->
                    _formState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to save trade."
                        )
                    }
                }
            )
        }
    }

    fun deleteTrade(trade: Trade) {
        viewModelScope.launch {
            repository.deleteTrade(trade.id).fold(
                onSuccess = {
                    _snackbarMessage.value = "Deleted ${trade.assetSymbol} trade."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to delete trade."
                }
            )
        }
    }

    // --- Monthly PDF Reports & Auto-Month Check ---

    fun selectReportMonth(year: Int, monthZeroBased: Int) {
        _reportState.update {
            it.copy(
                selectedYear = year,
                selectedMonthZeroBased = monthZeroBased,
                generatedPdfFile = null,
                generatedForLabel = ""
            )
        }
    }

    fun checkPreviousMonthAutoReport(context: Context, trades: List<Trade>) {
        if (trades.isEmpty()) return
        val prevCal = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val prevYear = prevCal.get(Calendar.YEAR)
        val prevMonth = prevCal.get(Calendar.MONTH)
        val prevKey = String.format(Locale.US, "%04d-%02d", prevYear, prevMonth + 1)
        val prevTrades = AnalyticsEngine.filterByMonth(trades, prevYear, prevMonth)
        if (prevTrades.isEmpty()) return

        viewModelScope.launch {
            val lastGenerated = reportPreferences.lastAutoReportMonth.firstOrNull()
            if (lastGenerated != prevKey) {
                val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(prevCal.time)
                val file = withContext(Dispatchers.IO) {
                    runCatching {
                        MonthlyPdfGenerator.generateMonthlyReport(
                            context = context.applicationContext,
                            allTrades = trades,
                            year = prevYear,
                            monthZeroBased = prevMonth
                        )
                    }.getOrNull()
                }
                if (file != null) {
                    reportPreferences.markMonthReportGenerated(prevKey)
                    _reportState.update {
                        it.copy(
                            autoReportBannerText = "$monthLabel report auto-prepared (${prevTrades.size} trades).",
                            autoReportYear = prevYear,
                            autoReportMonth = prevMonth,
                            generatedPdfFile = it.generatedPdfFile ?: file,
                            generatedForLabel = it.generatedForLabel.ifBlank { monthLabel }
                        )
                    }
                }
            }
        }
    }

    fun dismissAutoReportBanner() {
        _reportState.update { it.copy(autoReportBannerText = null) }
    }

    fun generateMonthlyPdf(context: Context, year: Int = _reportState.value.selectedYear, month: Int = _reportState.value.selectedMonthZeroBased) {
        val trades = (tradesState.value as? UiState.Success)?.data.orEmpty()
        _reportState.update { it.copy(isGenerating = true, selectedYear = year, selectedMonthZeroBased = month) }
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val label = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    MonthlyPdfGenerator.generateMonthlyReport(
                        context = context.applicationContext,
                        allTrades = trades,
                        year = year,
                        monthZeroBased = month
                    )
                }
            }
            result.fold(
                onSuccess = { file ->
                    _reportState.update {
                        it.copy(
                            isGenerating = false,
                            generatedPdfFile = file,
                            generatedForLabel = label
                        )
                    }
                    _snackbarMessage.value = "$label PDF report generated."
                },
                onFailure = { err ->
                    _reportState.update { it.copy(isGenerating = false) }
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to generate PDF report."
                }
            )
        }
    }

    fun openPdfPreview(context: Context) {
        val currentFile = _reportState.value.generatedPdfFile
        if (currentFile == null || !currentFile.exists()) {
            val trades = (tradesState.value as? UiState.Success)?.data.orEmpty()
            val y = _reportState.value.selectedYear
            val m = _reportState.value.selectedMonthZeroBased
            _reportState.update { it.copy(isGenerating = true) }
            viewModelScope.launch {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val label = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
                val pair = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = MonthlyPdfGenerator.generateMonthlyReport(context.applicationContext, trades, y, m)
                        val bitmaps = MonthlyPdfGenerator.renderPdfPagesToBitmaps(file)
                        file to bitmaps
                    }
                }
                pair.fold(
                    onSuccess = { (file, pages) ->
                        _reportState.update {
                            it.copy(
                                isGenerating = false,
                                generatedPdfFile = file,
                                generatedForLabel = label,
                                previewPages = pages,
                                showPreviewDialog = true
                            )
                        }
                    },
                    onFailure = { err ->
                        _reportState.update { it.copy(isGenerating = false) }
                        _snackbarMessage.value = err.localizedMessage ?: "Unable to preview PDF."
                    }
                )
            }
        } else {
            viewModelScope.launch {
                val pages = withContext(Dispatchers.IO) {
                    runCatching { MonthlyPdfGenerator.renderPdfPagesToBitmaps(currentFile) }.getOrDefault(emptyList())
                }
                _reportState.update {
                    it.copy(previewPages = pages, showPreviewDialog = true)
                }
            }
        }
    }

    fun closePdfPreview() {
        val oldPages = _reportState.value.previewPages
        _reportState.update { it.copy(showPreviewDialog = false, previewPages = emptyList()) }
        oldPages.forEach { if (!it.isRecycled) it.recycle() }
    }

    // --- Database Backup & Restore ---

    fun buildBackupJson(): String {
        val trades = (tradesState.value as? UiState.Success)?.data.orEmpty()
        return BackupSerializer.toJson(trades)
    }

    fun restoreFromBackupJson(jsonString: String) {
        val existingIds = (tradesState.value as? UiState.Success)?.data
            ?.map { it.id }
            ?.toSet()
            .orEmpty()
        viewModelScope.launch {
            repository.importTradesFromJson(jsonString, existingIds).fold(
                onSuccess = { count ->
                    _snackbarMessage.value = if (count > 0) {
                        "Restored $count new trade(s) from backup."
                    } else {
                        "Backup verified — all trades already exist (0 duplicates)."
                    }
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to restore backup file."
                }
            )
        }
    }

    private fun sanitizeDecimalInput(raw: String): String {
        var dotSeen = false
        val sb = StringBuilder()
        for (ch in raw) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !dotSeen -> {
                    dotSeen = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString().take(16)
    }

    private companion object {
        const val TAG = "TradingJournalVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
