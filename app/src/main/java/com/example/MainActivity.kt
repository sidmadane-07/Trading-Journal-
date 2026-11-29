package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.ReportPreferences
import com.example.data.TradeRepository
import com.example.model.UiState
import com.example.ui.screens.AddTradeScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.TradeHistoryScreen
import com.example.ui.theme.BackgroundTerminalBrush
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldEdgeTheme
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.viewmodel.TradingJournalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class JournalTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    ADD_TRADE("add_trade", R.string.nav_add_trade, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    HISTORY("trade_history", R.string.nav_history, Icons.Filled.History, Icons.Outlined.History),
    ANALYTICS("analytics", R.string.nav_analytics, Icons.Filled.Analytics, Icons.Outlined.Analytics),
    REPORTS("reports", R.string.nav_reports, Icons.Filled.PictureAsPdf, Icons.Outlined.PictureAsPdf)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            GoldEdgeTheme {
                GoldEdgeRoot()
            }
        }
    }
}

@Composable
private fun GoldEdgeRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            GoldEdgeAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun GoldEdgeAuthenticatedShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradingJournalViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TradingJournalViewModel(
                    repository = TradeRepository(db),
                    reportPreferences = ReportPreferences(app.applicationContext),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val tradesState by viewModel.tradesState.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val allTimeStats by viewModel.allTimeStats.collectAsStateWithLifecycle()
    val dashboardDateFilter by viewModel.dashboardDateFilter.collectAsStateWithLifecycle()
    val dashboardCustomRange by viewModel.dashboardCustomRange.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val filteredHistoryTrades by viewModel.filteredHistoryTrades.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val reportState by viewModel.reportState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(JournalTab.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Automatically prepare previous month's PDF report at the start of a new month
    LaunchedEffect(tradesState) {
        val trades = (tradesState as? UiState.Success)?.data
        if (!trades.isNullOrEmpty()) {
            viewModel.checkPreviousMonthAutoReport(context, trades)
        }
    }

    // Return to Dashboard when pressing back from secondary tabs
    if (currentTab != JournalTab.DASHBOARD && !formState.showCompletionStep) {
        BackHandler { currentTab = JournalTab.DASHBOARD }
    }

    val allTradesList = (tradesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundTerminalBrush)
    ) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = DeepNavy,
                        contentColor = CrispWhite,
                        actionColor = BrightGold
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = DeepNavy,
                        contentColor = CrispWhite,
                        tonalElevation = 0.dp
                    ) {
                        JournalTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrightGold,
                                    selectedTextColor = BrightGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                ),
                                modifier = Modifier.testTag("nav_${tab.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = DeepNavy,
                        contentColor = CrispWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        JournalTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrightGold,
                                    selectedTextColor = BrightGold,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.routeId}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentTab) {
                        JournalTab.DASHBOARD -> DashboardScreen(
                            tradesState = tradesState,
                            stats = dashboardStats,
                            allTimeStats = allTimeStats,
                            dateFilter = dashboardDateFilter,
                            customRange = dashboardCustomRange,
                            reportState = reportState,
                            userEmail = userEmail,
                            onSelectDateFilter = viewModel::setDashboardDateFilter,
                            onSelectCustomRange = viewModel::setDashboardCustomRange,
                            onAddTradeClick = {
                                viewModel.startNewTrade()
                                currentTab = JournalTab.ADD_TRADE
                            },
                            onOpenReportsClick = { currentTab = JournalTab.REPORTS },
                            onDismissAutoReportBanner = viewModel::dismissAutoReportBanner,
                            onSignOutClick = {
                                signOutUser(credentialManager = credentialManager, scope = scope)
                            }
                        )

                        JournalTab.ADD_TRADE -> AddTradeScreen(
                            formState = formState,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSymbol = viewModel::selectSymbol,
                            onCustomSymbolChange = viewModel::updateCustomSymbol,
                            onCustomMultiplierChange = viewModel::updateCustomMultiplier,
                            onDirectionChange = viewModel::updateDirection,
                            onDateChange = viewModel::updateTradeDate,
                            onEntryChange = viewModel::updateEntryPrice,
                            onExitChange = viewModel::updateExitPrice,
                            onStopLossChange = viewModel::updateStopLoss,
                            onTakeProfitChange = viewModel::updateTakeProfit,
                            onPositionSizeChange = viewModel::updatePositionSize,
                            onOutcomeChange = viewModel::updateOutcome,
                            onDurationHoursChange = viewModel::updateDurationHours,
                            onDurationMinutesChange = viewModel::updateDurationMinutes,
                            onProceedToCompletion = viewModel::proceedToCompletionStep,
                            onBackFromCompletion = viewModel::backFromCompletionStep,
                            onSaveTrade = {
                                viewModel.saveTrade(
                                    onSaved = { currentTab = JournalTab.HISTORY }
                                )
                            },
                            onCancelEdit = {
                                viewModel.startNewTrade()
                                currentTab = JournalTab.HISTORY
                            }
                        )

                        JournalTab.HISTORY -> TradeHistoryScreen(
                            allTrades = allTradesList,
                            filteredTrades = filteredHistoryTrades,
                            filterState = historyFilter,
                            onSearchChange = viewModel::updateHistorySearch,
                            onAssetFilterChange = viewModel::updateHistoryAssetFilter,
                            onDirectionFilterChange = viewModel::updateHistoryDirectionFilter,
                            onOutcomeFilterChange = viewModel::updateHistoryOutcomeFilter,
                            onDateFilterChange = viewModel::updateHistoryDateFilter,
                            onCustomDateRangeChange = viewModel::updateHistoryCustomDateRange,
                            onClearFilters = viewModel::clearHistoryFilters,
                            onEditTrade = { trade ->
                                viewModel.startEditTrade(trade)
                                currentTab = JournalTab.ADD_TRADE
                            },
                            onDeleteTrade = viewModel::deleteTrade,
                            onAddTradeClick = {
                                viewModel.startNewTrade()
                                currentTab = JournalTab.ADD_TRADE
                            }
                        )

                        JournalTab.ANALYTICS -> AnalyticsScreen(
                            stats = allTimeStats,
                            onAddTradeClick = {
                                viewModel.startNewTrade()
                                currentTab = JournalTab.ADD_TRADE
                            }
                        )

                        JournalTab.REPORTS -> ReportsScreen(
                            allTrades = allTradesList,
                            reportState = reportState,
                            onSelectMonth = viewModel::selectReportMonth,
                            onGeneratePdf = { year, month ->
                                viewModel.generateMonthlyPdf(context, year, month)
                            },
                            onPreviewPdf = { viewModel.openPdfPreview(context) },
                            onClosePreview = viewModel::closePdfPreview,
                            onBuildBackupJson = viewModel::buildBackupJson,
                            onRestoreBackupJson = viewModel::restoreFromBackupJson,
                            onShowMessage = viewModel::showMessage
                        )
                    }
                }
            }
        }
    }
}
