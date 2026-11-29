package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculationResult
import com.example.domain.TradeCalculator
import com.example.model.AssetCategory
import com.example.model.CalculationMode
import com.example.model.InstrumentCatalog
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BreakevenSlate
import com.example.ui.theme.BreakevenSurface
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DividerNavy
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LightGrey
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedSurface
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenSurface
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSurface
import com.example.ui.viewmodel.TradeFormState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTradeScreen(
    formState: TradeFormState,
    onSelectCategory: (AssetCategory) -> Unit,
    onSelectSymbol: (String, Boolean) -> Unit,
    onCustomSymbolChange: (String) -> Unit,
    onCustomMultiplierChange: (String) -> Unit,
    onDirectionChange: (TradeDirection) -> Unit,
    onDateChange: (Long) -> Unit,
    onEntryChange: (String) -> Unit,
    onExitChange: (String) -> Unit,
    onStopLossChange: (String) -> Unit,
    onTakeProfitChange: (String) -> Unit,
    onPositionSizeChange: (String) -> Unit,
    onOutcomeChange: (TradeOutcome) -> Unit,
    onDurationHoursChange: (String) -> Unit,
    onDurationMinutesChange: (String) -> Unit,
    onProceedToCompletion: () -> Unit,
    onBackFromCompletion: () -> Unit,
    onSaveTrade: () -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (formState.showCompletionStep) {
        BackHandler { onBackFromCompletion() }
        TradeCompletionScreen(
            formState = formState,
            onOutcomeChange = onOutcomeChange,
            onDurationHoursChange = onDurationHoursChange,
            onDurationMinutesChange = onDurationMinutesChange,
            onBack = onBackFromCompletion,
            onConfirmSave = onSaveTrade,
            modifier = modifier
        )
        return
    }

    var showDatePicker by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM dd, yyyy", Locale.US) }
    val activeSpec = remember(formState.activeSymbol) {
        InstrumentCatalog.findBySymbol(formState.activeSymbol)
    }
    val showMultiplierInput = formState.isCustomSymbol ||
        activeSpec == null ||
        activeSpec.calculationMode == CalculationMode.QUOTE_CURRENCY

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = if (formState.editingTradeId != null) "Edit Trade" else "Add New Trade",
                    subtitle = "No commission, swap, or session fields required",
                    modifier = Modifier.weight(1f)
                )
                if (formState.editingTradeId != null) {
                    TextButton(onClick = onCancelEdit) {
                        Text("Cancel Edit", color = LossRed)
                    }
                }
            }

            // A. Select Trading Asset
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "A. Select Trading Asset",
                    subtitle = activeSpec?.specDescription ?: "Custom instrument specification"
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Asset Category tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssetCategory.entries.forEach { category ->
                        val selected = formState.selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(category) },
                            label = { Text(category.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DeepNavy,
                                labelColor = LightGrey,
                                selectedContainerColor = GoldContainer,
                                selectedLabelColor = BrightGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder,
                                selectedBorderColor = MetallicGold
                            ),
                            modifier = Modifier.testTag("category_${category.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Instruments in selected category + Custom option
                val instruments = InstrumentCatalog.byCategory(formState.selectedCategory)
                if (instruments.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        instruments.forEach { spec ->
                            val selected = !formState.isCustomSymbol && formState.selectedSymbol == spec.symbol
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSymbol(spec.symbol, false) },
                                label = { Text(spec.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ElevatedNavy,
                                    labelColor = CrispWhite,
                                    selectedContainerColor = MetallicGold,
                                    selectedLabelColor = DeepNavy
                                ),
                                modifier = Modifier.testTag("symbol_${spec.symbol.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = formState.isCustomSymbol,
                            onClick = { onSelectSymbol("", true) },
                            label = { Text("Other (Custom)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ElevatedNavy,
                                labelColor = BrightGold,
                                selectedContainerColor = MetallicGold,
                                selectedLabelColor = DeepNavy
                            ),
                            modifier = Modifier.testTag("symbol_custom_chip")
                        )
                    }
                }

                if (formState.isCustomSymbol || formState.selectedCategory == AssetCategory.CUSTOM) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LuxuryTextField(
                        value = formState.customSymbolText,
                        onValueChange = onCustomSymbolChange,
                        label = "Custom Symbol (e.g. GER40, WTI, AVAXUSD)",
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_symbol_input")
                    )
                }

                if (showMultiplierInput) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LuxuryTextField(
                        value = formState.customMultiplierText,
                        onValueChange = onCustomMultiplierChange,
                        label = if (activeSpec?.calculationMode == CalculationMode.QUOTE_CURRENCY) {
                            "Optional USD Multiplier (leave blank for ${activeSpec.quoteCurrency})"
                        } else {
                            "Contract Multiplier (leave blank for Price Movement Only)"
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_multiplier_input")
                    )
                }
            }

            // B. Trade Direction
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "B. Trade Direction")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DirectionToggleCard(
                        direction = TradeDirection.BUY,
                        selected = formState.direction == TradeDirection.BUY,
                        onClick = { onDirectionChange(TradeDirection.BUY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direction_buy_button")
                    )
                    DirectionToggleCard(
                        direction = TradeDirection.SELL,
                        selected = formState.direction == TradeDirection.SELL,
                        onClick = { onDirectionChange(TradeDirection.SELL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direction_sell_button")
                    )
                }
            }

            // C. Trade Information
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "C. Trade Information")
                Spacer(modifier = Modifier.height(12.dp))

                // 1. Trade Date
                Surface(
                    color = DeepNavy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .testTag("trade_date_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Trade Date",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSlate
                            )
                            Text(
                                text = dateFmt.format(Date(formState.tradeDateEpochMs)),
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = stringResource(R.string.cd_calendar),
                            tint = BrightGold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Entry & 3. Exit Price
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryTextField(
                        value = formState.entryPriceText,
                        onValueChange = onEntryChange,
                        label = "Entry Price",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("entry_price_input")
                    )
                    LuxuryTextField(
                        value = formState.exitPriceText,
                        onValueChange = onExitChange,
                        label = "Exit Price",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("exit_price_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4. Stop-Loss & 5. Take-Profit (Optional)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryTextField(
                        value = formState.stopLossText,
                        onValueChange = onStopLossChange,
                        label = "Stop-Loss Price",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stop_loss_input")
                    )
                    LuxuryTextField(
                        value = formState.takeProfitText,
                        onValueChange = onTakeProfitChange,
                        label = "Take-Profit (Opt)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("take_profit_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 6. Position Size / Lot Size
                val unitHint = activeSpec?.unitLabel ?: "Lots / Units"
                LuxuryTextField(
                    value = formState.positionSizeText,
                    onValueChange = onPositionSizeChange,
                    label = "Position Size / Lot Size ($unitHint)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("position_size_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 7. Quick Trade Duration preview input
                Text(
                    text = "How long did this trade take to complete?",
                    style = MaterialTheme.typography.titleSmall,
                    color = LightGrey
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryTextField(
                        value = formState.durationHoursText,
                        onValueChange = onDurationHoursChange,
                        label = "Hours",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("duration_hours_input")
                    )
                    LuxuryTextField(
                        value = formState.durationMinutesText,
                        onValueChange = onDurationMinutesChange,
                        label = "Minutes",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("duration_minutes_input")
                    )
                }
            }

            // Live Automatic Profit & Risk-Reward Calculator Card
            LiveCalculatorCard(
                formState = formState,
                calc = formState.calculation
            )

            if (!formState.errorMessage.isNullOrBlank()) {
                Surface(
                    color = LossRedSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LossRed.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = LossRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = LossRed
                        )
                    }
                }
            }

            GoldGradientButton(
                text = "Continue to Trade Completion",
                enabled = formState.calculation.isValid,
                icon = Icons.Default.CheckCircle,
                onClick = onProceedToCompletion,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("continue_completion_button")
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = formState.tradeDateEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            onDateChange(AnalyticsEngine.utcPickerMillisToLocalDay(it))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = BrightGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = LightGrey)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun LiveCalculatorCard(
    formState: TradeFormState,
    calc: TradeCalculationResult
) {
    val borderColor = when {
        !calc.isValid && formState.entryPriceText.isNotEmpty() -> LossRed.copy(alpha = 0.7f)
        calc.isValid && calc.calculatedOutcome == TradeOutcome.PROFIT -> ProfitGreen.copy(alpha = 0.55f)
        calc.isValid && calc.calculatedOutcome == TradeOutcome.LOSS -> LossRed.copy(alpha = 0.55f)
        else -> MetallicGold.copy(alpha = 0.45f)
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_calculator_card"),
        borderColor = borderColor
    ) {
        SectionHeader(
            title = "Automatic Profit & Risk-Reward Calculator",
            subtitle = if (calc.isValid) calc.instrumentSpecLabel else "Real-time calculation updates as you type"
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (!calc.isValid) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (formState.entryPriceText.isNotEmpty() && formState.stopLossText.isNotEmpty()) {
                        Icons.Default.ErrorOutline
                    } else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (formState.entryPriceText.isNotEmpty() && formState.stopLossText.isNotEmpty()) LossRed else BrightGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = calc.validationError ?: "Enter Entry, Exit, Stop-Loss, and Size to calculate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (formState.entryPriceText.isNotEmpty() && formState.stopLossText.isNotEmpty()) LossRed else LightGrey
                )
            }
            return@GlassCard
        }

        val outcomeColor = when (calc.calculatedOutcome) {
            TradeOutcome.PROFIT -> ProfitGreen
            TradeOutcome.LOSS -> LossRed
            TradeOutcome.BREAKEVEN -> BreakevenSlate
        }

        // Top Headline Result
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (calc.monetaryPnlAvailable) "ESTIMATED GROSS P/L" else "PRICE MOVEMENT ONLY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate
                )
                Text(
                    text = if (calc.monetaryPnlAvailable) {
                        TradeCalculator.formatSignedMoney(calc.grossProfitLoss, calc.quoteCurrency, true)
                    } else {
                        TradeCalculator.formatSignedPriceDiff(calc.priceDifference, formState.activeSymbol)
                    },
                    style = MonoMediumStyle.copy(fontSize = 24.sp),
                    color = outcomeColor,
                    modifier = Modifier.testTag("calculated_pnl_text")
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("ACTUAL R:R", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                Text(
                    text = TradeCalculator.formatRiskReward(calc.actualRiskRewardRatio),
                    style = MonoMediumStyle.copy(fontSize = 22.sp),
                    color = BrightGold,
                    modifier = Modifier.testTag("calculated_rr_text")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = DividerNavy)
        Spacer(modifier = Modifier.height(10.dp))

        // Detailed breakdown rows required by spec
        CalcDetailRow("Entry Price", formState.entryPriceText)
        CalcDetailRow("Exit Price", formState.exitPriceText)
        CalcDetailRow("Stop-Loss", formState.stopLossText)
        CalcDetailRow(
            "Price Difference",
            TradeCalculator.formatSignedPriceDiff(calc.priceDifference, formState.activeSymbol),
            valueColor = outcomeColor
        )
        CalcDetailRow(
            "Risk Distance",
            TradeCalculator.formatPrice(calc.riskDistance, formState.activeSymbol)
        )
        CalcDetailRow(
            "Potential R:R (TP)",
            calc.potentialRiskRewardRatio?.let { TradeCalculator.formatRiskReward(it) } ?: "Not set",
            valueColor = BrightGold
        )
        CalcDetailRow(
            "Calculated Result",
            calc.calculatedOutcome.label,
            valueColor = outcomeColor
        )

        if (!calc.warningMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = WarningAmberSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = calc.warningMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun CalcDetailRow(
    label: String,
    value: String,
    valueColor: Color = CrispWhite
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
        Text(text = value, style = MonoSmallStyle, color = valueColor)
    }
}

@Composable
private fun TradeCompletionScreen(
    formState: TradeFormState,
    onOutcomeChange: (TradeOutcome) -> Unit,
    onDurationHoursChange: (String) -> Unit,
    onDurationMinutesChange: (String) -> Unit,
    onBack: () -> Unit,
    onConfirmSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val calc = formState.calculation
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("completion_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = BrightGold
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                SectionHeader(
                    title = "Trade Completion",
                    subtitle = "${formState.activeSymbol} • ${formState.direction.label} • ${TradeCalculator.formatRiskReward(calc.actualRiskRewardRatio)}"
                )
            }

            // Summary strip
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MetallicGold.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("CALCULATED RESULT", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Text(
                            text = if (calc.monetaryPnlAvailable) {
                                TradeCalculator.formatSignedMoney(calc.grossProfitLoss, calc.quoteCurrency, true)
                            } else {
                                "${TradeCalculator.formatSignedPriceDiff(calc.priceDifference, formState.activeSymbol)} (Price Move Only)"
                            },
                            style = MonoMediumStyle.copy(fontSize = 20.sp),
                            color = when (calc.calculatedOutcome) {
                                TradeOutcome.PROFIT -> ProfitGreen
                                TradeOutcome.LOSS -> LossRed
                                TradeOutcome.BREAKEVEN -> BreakevenSlate
                            }
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PRICE MOVE", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Text(
                            text = calc.calculatedOutcome.label,
                            style = MonoSmallStyle,
                            color = BrightGold
                        )
                    }
                }
            }

            // Question 1: What was the result of this trade?
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Question 1",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrightGold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "What was the result of this trade?",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TradeOutcome.entries.forEach { outcome ->
                        val selected = formState.selectedOutcome == outcome
                        val (bg, fg) = when (outcome) {
                            TradeOutcome.PROFIT -> ProfitGreenSurface to ProfitGreen
                            TradeOutcome.LOSS -> LossRedSurface to LossRed
                            TradeOutcome.BREAKEVEN -> BreakevenSurface to BreakevenSlate
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) bg else DeepNavy)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) fg else SubtleBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onOutcomeChange(outcome) }
                                .padding(vertical = 16.dp)
                                .testTag("outcome_${outcome.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = outcome.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) fg else LightGrey
                            )
                        }
                    }
                }

                // Mismatch warning if selected outcome contradicts calculated price movement
                if (formState.outcomeMismatchWarning) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = WarningAmberSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarningAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("outcome_mismatch_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Mismatch detected: Your prices indicate ${calc.calculatedOutcome.label}, but you selected ${formState.selectedOutcome.label}. Please verify Entry, Exit, or Direction before saving.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber
                            )
                        }
                    }
                }
            }

            // Question 2: How long did this trade take to complete?
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Question 2",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrightGold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "How long did this trade take to complete?",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LuxuryTextField(
                        value = formState.durationHoursText,
                        onValueChange = onDurationHoursChange,
                        label = "Hours",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("completion_hours_input")
                    )
                    LuxuryTextField(
                        value = formState.durationMinutesText,
                        onValueChange = onDurationMinutesChange,
                        label = "Minutes",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("completion_minutes_input")
                    )
                }
            }

            if (!formState.errorMessage.isNullOrBlank()) {
                Text(
                    text = formState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = LossRed
                )
            }

            GoldGradientButton(
                text = if (formState.editingTradeId != null) "Save Trade Changes" else "Confirm & Save Trade",
                isLoading = formState.isSaving,
                icon = Icons.Default.Save,
                onClick = onConfirmSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_trade_button")
            )
        }
    }
}

@Composable
private fun DirectionToggleCard(
    direction: TradeDirection,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (direction == TradeDirection.BUY) ProfitGreen else LossRed
    val bg = when {
        selected && direction == TradeDirection.BUY -> ProfitGreenSurface
        selected && direction == TradeDirection.SELL -> LossRedSurface
        else -> DeepNavy
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else SubtleBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (direction == TradeDirection.BUY) {
                    Icons.AutoMirrored.Filled.TrendingUp
                } else {
                    Icons.AutoMirrored.Filled.TrendingDown
                },
                contentDescription = null,
                tint = if (selected) accent else MutedSlate,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = direction.label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) accent else LightGrey
            )
        }
    }
}

@Composable
private fun LuxuryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MetallicGold,
            unfocusedBorderColor = SubtleBorder,
            focusedLabelColor = BrightGold,
            unfocusedLabelColor = MutedSlate,
            focusedTextColor = CrispWhite,
            unfocusedTextColor = CrispWhite,
            cursorColor = BrightGold,
            focusedContainerColor = DeepNavy,
            unfocusedContainerColor = DeepNavy
        ),
        modifier = modifier
    )
}
