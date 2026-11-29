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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.model.DateFilterOption
import com.example.model.Trade
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import com.example.ui.components.DirectionBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.OutcomeBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BreakevenSlate
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DividerNavy
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LightGrey
import com.example.ui.theme.LossRed
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.HistoryFilterState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeHistoryScreen(
    allTrades: List<Trade>,
    filteredTrades: List<Trade>,
    filterState: HistoryFilterState,
    onSearchChange: (String) -> Unit,
    onAssetFilterChange: (String?) -> Unit,
    onDirectionFilterChange: (TradeDirection?) -> Unit,
    onOutcomeFilterChange: (TradeOutcome?) -> Unit,
    onDateFilterChange: (DateFilterOption) -> Unit,
    onCustomDateRangeChange: (Long, Long) -> Unit,
    onClearFilters: () -> Unit,
    onEditTrade: (Trade) -> Unit,
    onDeleteTrade: (Trade) -> Unit,
    onAddTradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteTrade by remember { mutableStateOf<Trade?>(null) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val availableAssets = remember(allTrades) {
        allTrades.map { it.assetSymbol }.distinct().sorted()
    }
    val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
        filterState.assetFilter != null ||
        filterState.directionFilter != null ||
        filterState.outcomeFilter != null ||
        filterState.dateFilter != DateFilterOption.ALL

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Trade History",
                        subtitle = "${filteredTrades.size} of ${allTrades.size} trade(s) shown",
                        modifier = Modifier.weight(1f)
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("clear_history_filters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterAltOff,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", color = BrightGold)
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search symbol, category, direction...", color = MutedSlate) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = BrightGold
                        )
                    },
                    trailingIcon = if (filterState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.cd_clear),
                                    tint = LightGrey
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MetallicGold,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = CrispWhite,
                        unfocusedTextColor = CrispWhite,
                        focusedContainerColor = DeepNavy,
                        unfocusedContainerColor = DeepNavy
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }

            // Direction + Outcome + Date filter row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // BUY / SELL chips
                        TradeDirection.entries.forEach { dir ->
                            val selected = filterState.directionFilter == dir
                            FilterChip(
                                selected = selected,
                                onClick = { onDirectionFilterChange(if (selected) null else dir) },
                                label = { Text(dir.label) },
                                colors = historyChipColors(
                                    selectedAccent = if (dir == TradeDirection.BUY) ProfitGreen else LossRed
                                ),
                                border = historyChipBorder(selected, if (dir == TradeDirection.BUY) ProfitGreen else LossRed),
                                modifier = Modifier.testTag("history_filter_dir_${dir.name.lowercase()}")
                            )
                        }

                        // PROFIT / LOSS / BREAKEVEN chips
                        TradeOutcome.entries.forEach { outcome ->
                            val selected = filterState.outcomeFilter == outcome
                            val accent = when (outcome) {
                                TradeOutcome.PROFIT -> ProfitGreen
                                TradeOutcome.LOSS -> LossRed
                                TradeOutcome.BREAKEVEN -> BreakevenSlate
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onOutcomeFilterChange(if (selected) null else outcome) },
                                label = { Text(outcome.label) },
                                colors = historyChipColors(selectedAccent = accent),
                                border = historyChipBorder(selected, accent),
                                modifier = Modifier.testTag("history_filter_outcome_${outcome.name.lowercase()}")
                            )
                        }

                        // Date filter chips
                        listOf(
                            DateFilterOption.TODAY,
                            DateFilterOption.THIS_WEEK,
                            DateFilterOption.THIS_MONTH,
                            DateFilterOption.CUSTOM
                        ).forEach { opt ->
                            val selected = filterState.dateFilter == opt
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (opt == DateFilterOption.CUSTOM) {
                                        showDateRangeDialog = true
                                    } else {
                                        onDateFilterChange(if (selected) DateFilterOption.ALL else opt)
                                    }
                                },
                                label = { Text(opt.label) },
                                leadingIcon = if (opt == DateFilterOption.CUSTOM) {
                                    { Icon(Icons.Default.CalendarMonth, null, Modifier.size(15.dp)) }
                                } else null,
                                colors = historyChipColors(selectedAccent = BrightGold),
                                border = historyChipBorder(selected, MetallicGold)
                            )
                        }
                    }

                    // Asset Filter Chips
                    if (availableAssets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = filterState.assetFilter == null,
                                onClick = { onAssetFilterChange(null) },
                                label = { Text("All Assets") },
                                colors = historyChipColors(BrightGold),
                                border = historyChipBorder(filterState.assetFilter == null, MetallicGold)
                            )
                            availableAssets.forEach { symbol ->
                                val selected = filterState.assetFilter == symbol
                                FilterChip(
                                    selected = selected,
                                    onClick = { onAssetFilterChange(if (selected) null else symbol) },
                                    label = { Text(symbol) },
                                    colors = historyChipColors(BrightGold),
                                    border = historyChipBorder(selected, MetallicGold),
                                    modifier = Modifier.testTag("history_filter_asset_${symbol.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            if (filteredTrades.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.History,
                        title = if (allTrades.isEmpty()) "No Trades Logged Yet" else "No Matching Trades",
                        subtitle = if (allTrades.isEmpty()) {
                            "Record your trades to build a searchable multi-asset ledger."
                        } else {
                            "Adjust or clear your active search and filters to see your trades."
                        },
                        actionLabel = if (allTrades.isEmpty()) "Add First Trade" else "Clear Filters",
                        onActionClick = if (allTrades.isEmpty()) onAddTradeClick else onClearFilters
                    )
                }
            } else {
                items(items = filteredTrades, key = { it.id }) { trade ->
                    TradeHistoryCard(
                        trade = trade,
                        onEdit = { onEditTrade(trade) },
                        onDelete = { pendingDeleteTrade = trade }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    pendingDeleteTrade?.let { trade ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTrade = null },
            containerColor = DeepNavy,
            title = { Text("Delete Trade?", color = CrispWhite) },
            text = {
                Text(
                    "Permanently delete your ${trade.assetSymbol} (${trade.direction}) trade? Dashboard and report statistics will update automatically.",
                    color = LightGrey
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTrade(trade)
                        pendingDeleteTrade = null
                    },
                    modifier = Modifier.testTag("confirm_delete_trade_button")
                ) {
                    Text("Delete", color = LossRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTrade = null }) {
                    Text("Cancel", color = LightGrey)
                }
            }
        )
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
                            onCustomDateRangeChange(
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
            DateRangePicker(state = pickerState, modifier = Modifier.height(460.dp))
        }
    }
}

@Composable
private fun TradeHistoryCard(
    trade: Trade,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val outcome = trade.outcomeEnum()
    val accentColor = when (outcome) {
        TradeOutcome.PROFIT -> ProfitGreen
        TradeOutcome.LOSS -> LossRed
        TradeOutcome.BREAKEVEN -> BreakevenSlate
    }
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trade_card_${trade.id}"),
        borderColor = accentColor.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = trade.assetSymbol,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = BrightGold
                )
                DirectionBadge(direction = trade.directionEnum())
                OutcomeBadge(outcome = outcome)
            }
            Text(
                text = if (trade.monetaryPnlAvailable) {
                    TradeCalculator.formatSignedMoney(trade.grossProfitLoss, trade.quoteCurrency, true)
                } else {
                    TradeCalculator.formatSignedPriceDiff(trade.priceDifference, trade.assetSymbol)
                },
                style = MonoMediumStyle.copy(fontSize = 18.sp),
                color = accentColor
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = DividerNavy)
        Spacer(modifier = Modifier.height(10.dp))

        // Prices Row: Entry | Exit | Stop-Loss
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PriceMiniCol("ENTRY", TradeCalculator.formatPrice(trade.entryPrice, trade.assetSymbol))
            PriceMiniCol("EXIT", TradeCalculator.formatPrice(trade.exitPrice, trade.assetSymbol))
            PriceMiniCol("STOP-LOSS", TradeCalculator.formatPrice(trade.stopLoss, trade.assetSymbol))
            PriceMiniCol("R:R", TradeCalculator.formatRiskReward(trade.riskRewardRatio), BrightGold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Footer: Date, Duration, Edit & Delete actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = dateFmt.format(Date(trade.tradeDateEpochMs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = TradeCalculator.formatDuration(trade.durationMinutes),
                        style = MonoSmallStyle,
                        color = LightGrey
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_trade_${trade.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.cd_edit_trade),
                        tint = BrightGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_trade_${trade.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_delete_trade),
                        tint = LossRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceMiniCol(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = CrispWhite
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Text(text = value, style = MonoSmallStyle, color = valueColor)
    }
}

@Composable
private fun historyChipColors(selectedAccent: androidx.compose.ui.graphics.Color) =
    FilterChipDefaults.filterChipColors(
        containerColor = DeepNavy,
        labelColor = LightGrey,
        selectedContainerColor = selectedAccent.copy(alpha = 0.2f),
        selectedLabelColor = selectedAccent,
        selectedLeadingIconColor = selectedAccent
    )

@Composable
private fun historyChipBorder(selected: Boolean, accent: androidx.compose.ui.graphics.Color) =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = SubtleBorder,
        selectedBorderColor = accent
    )
