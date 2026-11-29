package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.AnalyticsEngine
import com.example.domain.TradeCalculator
import com.example.model.Trade
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldGradientButton
import com.example.ui.components.SectionHeader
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
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SubtleBorder
import com.example.ui.viewmodel.ReportUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReportsScreen(
    allTrades: List<Trade>,
    reportState: ReportUiState,
    onSelectMonth: (Int, Int) -> Unit,
    onGeneratePdf: (Int, Int) -> Unit,
    onPreviewPdf: () -> Unit,
    onClosePreview: () -> Unit,
    onBuildBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val selectedMonthLabel = remember(reportState.selectedYear, reportState.selectedMonthZeroBased) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, reportState.selectedYear)
            set(Calendar.MONTH, reportState.selectedMonthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }

    val monthTrades = remember(allTrades, reportState.selectedYear, reportState.selectedMonthZeroBased) {
        AnalyticsEngine.filterByMonth(allTrades, reportState.selectedYear, reportState.selectedMonthZeroBased)
    }
    val monthStats = remember(monthTrades) {
        AnalyticsEngine.computeStats(monthTrades)
    }

    // SAF Download PDF launcher (zero storage permissions)
    val downloadPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val srcFile = reportState.generatedPdfFile
        if (uri != null && srcFile != null && srcFile.exists()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    srcFile.inputStream().use { input -> input.copyTo(out) }
                }
            }.onSuccess {
                onShowMessage("PDF saved successfully to device storage.")
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "Unable to save PDF.")
            }
        }
    }

    // SAF Export JSON Backup launcher
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowMessage("Journal backup exported (${allTrades.size} trades).")
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "Failed to export backup.")
            }
        }
    }

    // SAF Restore JSON Backup launcher
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    onRestoreBackupJson(text)
                } else {
                    onShowMessage("Selected backup file is empty.")
                }
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "Failed to read backup file.")
            }
        }
    }

    fun sharePdfFile(file: File) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "GOLD EDGE Monthly Trading Report — ${reportState.generatedForLabel}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Monthly PDF Report"))
        }.onFailure { err ->
            onShowMessage(err.localizedMessage ?: "Unable to share PDF.")
        }
    }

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
                    title = "Monthly PDF Reports",
                    subtitle = "3-page luxury dark navy & gold executive journal (no commissions/swaps)"
                )
            }

            // Auto-prepared previous month reminder
            if (reportState.autoReportYear != null && reportState.autoReportMonth != null) {
                item {
                    Surface(
                        color = GoldContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = BrightGold
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Previous Month Auto-Prepared",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrightGold
                                )
                                Text(
                                    text = reportState.autoReportBannerText
                                        ?: "Your end-of-month report is ready to preview, download, or share.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                            }
                        }
                    }
                }
            }

            // Month & Year Selector Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MetallicGold.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "SELECT REPORT PERIOD",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSlate
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, reportState.selectedYear)
                                    set(Calendar.MONTH, reportState.selectedMonthZeroBased)
                                    add(Calendar.MONTH, -1)
                                }
                                onSelectMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
                            },
                            modifier = Modifier.testTag("report_prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                                tint = BrightGold
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = selectedMonthLabel,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrightGold,
                                modifier = Modifier.testTag("report_selected_month")
                            )
                            Text(
                                text = "${monthStats.totalTrades} trade(s) in period",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightGrey
                            )
                        }

                        IconButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, reportState.selectedYear)
                                    set(Calendar.MONTH, reportState.selectedMonthZeroBased)
                                    add(Calendar.MONTH, 1)
                                }
                                onSelectMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
                            },
                            modifier = Modifier.testTag("report_next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next month",
                                tint = BrightGold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = DividerNavy)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Monthly Preview Metrics
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReportPreviewStat(
                            label = "NET P/L",
                            value = TradeCalculator.formatSignedMoney(monthStats.netProfitLoss),
                            color = if (monthStats.netProfitLoss >= 0.0) ProfitGreen else LossRed
                        )
                        ReportPreviewStat(
                            label = "WIN RATE",
                            value = "${TradeCalculator.formatNumber(monthStats.winRate, 1)}%",
                            color = BrightGold
                        )
                        ReportPreviewStat(
                            label = "AVG R:R",
                            value = TradeCalculator.formatRiskReward(monthStats.averageRiskReward),
                            color = CrispWhite
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Generate PDF Primary Action
                    GoldGradientButton(
                        text = "Generate PDF Report",
                        isLoading = reportState.isGenerating,
                        icon = Icons.Default.PictureAsPdf,
                        onClick = { onGeneratePdf(reportState.selectedYear, reportState.selectedMonthZeroBased) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_pdf_button")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Preview / Download / Share Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val fileReady = reportState.generatedPdfFile != null && reportState.generatedPdfFile.exists()

                        OutlinedButton(
                            onClick = onPreviewPdf,
                            border = BorderStroke(1.dp, MetallicGold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightGold),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_pdf_button")
                        ) {
                            Icon(Icons.Default.Visibility, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview", maxLines = 1, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                if (fileReady) {
                                    val safeName = reportState.generatedPdfFile!!.name
                                    downloadPdfLauncher.launch(safeName)
                                } else {
                                    onShowMessage("Generate the PDF report first before downloading.")
                                }
                            },
                            border = BorderStroke(1.dp, if (fileReady) MetallicGold else SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (fileReady) CrispWhite else MutedSlate
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_pdf_button")
                        ) {
                            Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download", maxLines = 1, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                if (fileReady) {
                                    sharePdfFile(reportState.generatedPdfFile!!)
                                } else {
                                    onShowMessage("Generate the PDF report first before sharing.")
                                }
                            },
                            border = BorderStroke(1.dp, if (fileReady) MetallicGold else SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (fileReady) CrispWhite else MutedSlate
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", maxLines = 1, fontSize = 13.sp)
                        }
                    }

                    if (reportState.generatedPdfFile != null && reportState.generatedPdfFile.exists()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Ready: ${reportState.generatedPdfFile.name} (${reportState.generatedPdfFile.length() / 1024} KB)",
                            style = MonoSmallStyle,
                            color = ProfitGreen
                        )
                    }
                }
            }

            // What's inside the PDF specification card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "PDF Report Structure",
                        subtitle = "Dark navy & gold executive layout with page numbers & timestamp"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ReportPageBullet("Page 1 • Monthly Overview", "GOLD EDGE branding, Total/Win/Loss/BE trades, Win Rate, Gross Profit & Loss, Net P/L, Avg R:R.")
                    Spacer(modifier = Modifier.height(8.dp))
                    ReportPageBullet("Page 2 • Detailed Trade History", "Full monthly ledger: Date, Asset, Direction, Entry, Exit, Stop-Loss, Result, P/L, R:R, Duration.")
                    Spacer(modifier = Modifier.height(8.dp))
                    ReportPageBullet("Page 3 • Performance Analysis", "Profit vs Loss visual, Daily Performance chart, Asset-wise breakdown, Best/Worst trade & Avg duration.")
                }
            }

            // Database Backup & Restore Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "Database Backup & Restore",
                        subtitle = "Cloud-synced automatically • Export or restore local JSON archives"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Calendar.getInstance().time)
                                exportBackupLauncher.launch("GOLD_EDGE_Backup_$stamp.json")
                            },
                            border = BorderStroke(1.dp, MetallicGold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightGold),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON")
                        }

                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                            border = BorderStroke(1.dp, SubtleBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrispWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // In-App Multi-Page PDF Preview Dialog
    if (reportState.showPreviewDialog) {
        Dialog(
            onDismissRequest = onClosePreview,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BackHandler { onClosePreview() }
            Surface(
                color = ObsidianBlack,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DeepNavy)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PDF Preview — ${reportState.generatedForLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            Text(
                                text = "${reportState.previewPages.size} page(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                        IconButton(onClick = onClosePreview, modifier = Modifier.testTag("close_pdf_preview_button")) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = CrispWhite
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(reportState.previewPages) { index, bitmap ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "PAGE ${index + 1} OF ${reportState.previewPages.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrightGold,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "PDF Page ${index + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(595f / 842f)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportPreviewStat(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Text(text = value, style = MonoMediumStyle, color = color)
    }
}

@Composable
private fun ReportPageBullet(title: String, detail: String) {
    Column {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = BrightGold)
        Text(text = detail, style = MaterialTheme.typography.bodySmall, color = LightGrey)
    }
}
