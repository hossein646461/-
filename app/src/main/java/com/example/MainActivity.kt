package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.QuickTransactionSheet
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.*
import com.example.ui.theme.GodLedgerTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReportsAndSettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GodLedgerRoot()
        }
    }
}

private data class BottomNavItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector
)

@Composable
fun GodLedgerRoot(
    mainViewModel: MainViewModel = hiltViewModel(),
    reportsViewModel: ReportsAndSettingsViewModel = hiltViewModel()
) {
    val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
    val splashFinished by mainViewModel.splashFinished.collectAsStateWithLifecycle()
    val isUnlocked by mainViewModel.isUnlocked.collectAsStateWithLifecycle()
    val lockError by mainViewModel.lockError.collectAsStateWithLifecycle()

    val summary by mainViewModel.dashboardSummary.collectAsStateWithLifecycle()
    val accounts by mainViewModel.accountsWithBalances.collectAsStateWithLifecycle()
    val entries by mainViewModel.journalEntries.collectAsStateWithLifecycle()
    val parties by mainViewModel.partiesWithBalances.collectAsStateWithLifecycle()
    val cheques by mainViewModel.cheques.collectAsStateWithLifecycle()
    val invoices by mainViewModel.invoices.collectAsStateWithLifecycle()

    val trialBalance by reportsViewModel.trialBalance.collectAsStateWithLifecycle()
    val profitAndLoss by reportsViewModel.profitAndLoss.collectAsStateWithLifecycle()
    val statementRows by reportsViewModel.statementRows.collectAsStateWithLifecycle()
    val auditLogs by reportsViewModel.auditLogs.collectAsStateWithLifecycle()
    val assistantMessages by reportsViewModel.assistantMessages.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        mainViewModel.messageFlow.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(Unit) {
        reportsViewModel.statusMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    GodLedgerTheme(themeMode = prefs.themeMode) {
        when {
            !splashFinished -> {
                SplashScreen(onFinished = { mainViewModel.completeSplash() })
            }
            prefs.isLockEnabled && !isUnlocked -> {
                LockScreen(
                    biometricEnabled = prefs.biometricEnabled,
                    lockError = lockError,
                    onPinEntered = { mainViewModel.unlockWithPin(it) },
                    onBiometricSuccess = { mainViewModel.unlockWithBiometric() },
                    onClearError = { mainViewModel.clearLockError() }
                )
            }
            else -> {
                MainNavigationShell(
                    mainViewModel = mainViewModel,
                    reportsViewModel = reportsViewModel,
                    snackbarHostState = snackbarHostState,
                    prefs = prefs,
                    summary = summary,
                    accounts = accounts,
                    entries = entries,
                    parties = parties,
                    cheques = cheques,
                    invoices = invoices,
                    trialBalance = trialBalance,
                    profitAndLoss = profitAndLoss,
                    statementRows = statementRows,
                    auditLogs = auditLogs,
                    assistantMessages = assistantMessages,
                    onShareMonthlyCard = {
                        reportsViewModel.generateAndShareVisualReport(
                            context = context,
                            summary = summary,
                            businessName = prefs.businessName,
                            unit = prefs.currencyUnit
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun MainNavigationShell(
    mainViewModel: MainViewModel,
    reportsViewModel: ReportsAndSettingsViewModel,
    snackbarHostState: SnackbarHostState,
    prefs: com.example.data.preferences.UserPreferences,
    summary: com.example.domain.DashboardSummary,
    accounts: List<com.example.domain.AccountWithBalance>,
    entries: List<com.example.domain.JournalEntryWithLines>,
    parties: List<com.example.domain.PartyWithBalance>,
    cheques: List<com.example.data.local.ChequeEntity>,
    invoices: List<com.example.domain.InvoiceWithItems>,
    trialBalance: List<com.example.domain.TrialBalanceRow>,
    profitAndLoss: com.example.domain.ProfitAndLossReport,
    statementRows: List<com.example.domain.AccountStatementRow>,
    auditLogs: List<com.example.data.local.AuditLogEntity>,
    assistantMessages: List<com.example.domain.AssistantMessage>,
    onShareMonthlyCard: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    var showQuickSheet by remember { mutableStateOf(false) }
    var quickSheetInitialTab by remember { mutableIntStateOf(0) }

    val bottomItems = remember {
        listOf(
            BottomNavItem(AppRoute.Dashboard, "داشبورد", Icons.Outlined.Home),
            BottomNavItem(AppRoute.Transactions, "تراکنش‌ها", Icons.Outlined.SwapVert),
            BottomNavItem(AppRoute.Reports, "گزارش‌ها", Icons.Outlined.Assessment),
            BottomNavItem(AppRoute.Assistant, "دستیار مالی", Icons.Outlined.AutoAwesome),
            BottomNavItem(AppRoute.Settings, "تنظیمات", Icons.Outlined.Settings)
        )
    }

    val isTopLevel = bottomItems.any { item ->
        currentDest?.hasRoute(item.route::class) == true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevel) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    bottomItems.forEach { item ->
                        val selected = currentDest?.hasRoute(item.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(AppRoute.Dashboard) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && isTopLevel) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            bottomItems.forEach { item ->
                                val selected = currentDest?.hasRoute(item.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(AppRoute.Dashboard) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Dashboard,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable<AppRoute.Dashboard> {
                        DashboardScreen(
                            summary = summary,
                            recentEntries = entries,
                            businessName = prefs.businessName,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onToggleHideAmounts = { mainViewModel.toggleHideAmounts() },
                            onOpenQuickEntry = { tab ->
                                quickSheetInitialTab = tab
                                showQuickSheet = true
                            },
                            onShareMonthlyCard = onShareMonthlyCard,
                            onNavigate = { route -> navController.navigate(route) }
                        )
                    }

                    composable<AppRoute.GeneralLedger> {
                        GeneralLedgerScreen(
                            accounts = accounts,
                            statementRows = statementRows,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onLoadStatement = { reportsViewModel.loadAccountStatement(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.JournalBook> {
                        JournalBookScreen(
                            entries = entries,
                            accounts = accounts,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onSaveManualVoucher = { dateMillis, desc, lines, onDone ->
                                mainViewModel.saveManualJournalVoucher(dateMillis, desc, lines, onDone)
                            },
                            onDeleteEntry = { mainViewModel.deleteJournalEntry(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Accounts> {
                        AccountsScreen(
                            accounts = accounts,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onAddAccount = { name, isCash, bankName, accNum, opening, onDone ->
                                mainViewModel.addBankOrCashAccount(name, isCash, bankName, accNum, opening, onDone)
                            },
                            onTransfer = { fromId, toId, amt, desc, dateMillis, onDone ->
                                mainViewModel.saveTransfer(fromId, toId, amt, desc, dateMillis, onDone)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Parties> {
                        PartiesScreen(
                            parties = parties,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onSaveParty = { id, name, type, phone, nid, eco, addr, notes, onDone ->
                                mainViewModel.saveParty(id, name, type, phone, nid, eco, addr, notes, onDone)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.DebtorsCreditors> {
                        DebtorsCreditorsScreen(
                            parties = parties,
                            accounts = accounts,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onSettleParty = { kind, amt, accId, partyId, partyName, desc ->
                                mainViewModel.saveQuickTransaction(kind, amt, accId, partyName, partyId, desc, System.currentTimeMillis())
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Cheques> {
                        ChequesScreen(
                            cheques = cheques,
                            accounts = accounts,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onSaveCheque = { dir, sayadi, bank, amt, due, issue, party, notes, onDone ->
                                mainViewModel.saveCheque(dir, sayadi, bank, amt, due, issue, party, notes, onDone)
                            },
                            onUpdateStatus = { id, status, targetAccId ->
                                mainViewModel.updateChequeStatus(id, status, targetAccId)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Invoices> {
                        InvoicesScreen(
                            invoices = invoices,
                            accounts = accounts,
                            preferences = prefs,
                            onCreateInvoice = { type, dateMillis, sName, sPhone, sNid, sEco, bName, bPhone, bNid, bEco, tax, paid, accId, notes, items, onCreated ->
                                mainViewModel.createInvoice(
                                    type, dateMillis, sName, sPhone, sNid, sEco,
                                    bName, bPhone, bNid, bEco, tax, paid, accId, notes, items, onCreated
                                )
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Transactions> {
                        TransactionsScreen(
                            entries = entries,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onOpenQuickEntry = {
                                quickSheetInitialTab = 0
                                showQuickSheet = true
                            },
                            onOpenJournalBook = { navController.navigate(AppRoute.JournalBook) },
                            onBack = null
                        )
                    }

                    composable<AppRoute.Reports> {
                        ReportsScreen(
                            trialBalance = trialBalance,
                            profitAndLoss = profitAndLoss,
                            cheques = cheques,
                            summary = summary,
                            businessName = prefs.businessName,
                            currencyUnit = prefs.currencyUnit,
                            hideAmounts = prefs.hideAmounts,
                            onLoadReports = { f, t -> reportsViewModel.loadReports(f, t) },
                            onShareVisualReport = onShareMonthlyCard,
                            onBack = null
                        )
                    }

                    composable<AppRoute.Assistant> {
                        AssistantScreen(
                            messages = assistantMessages,
                            suggestedQuestions = reportsViewModel.suggestedQuestions,
                            onAskQuestion = { q -> reportsViewModel.askAssistant(q, prefs.currencyUnit) },
                            onBack = null
                        )
                    }

                    composable<AppRoute.Settings> {
                        SettingsScreen(
                            preferences = prefs,
                            auditLogs = auditLogs,
                            onSetThemeMode = { reportsViewModel.setThemeMode(it) },
                            onSetCurrencyUnit = { reportsViewModel.setCurrencyUnit(it) },
                            onToggleHideAmounts = { mainViewModel.toggleHideAmounts() },
                            onSetPin = { reportsViewModel.setPin(it) },
                            onRemovePin = { reportsViewModel.removePin() },
                            onSetBiometric = { reportsViewModel.setBiometricEnabled(it) },
                            onUpdateBusinessProfile = { name, phone, nid, eco, tax ->
                                reportsViewModel.updateBusinessProfile(name, phone, nid, eco, tax)
                            },
                            onExportBackup = { uri, pwd ->
                                reportsViewModel.exportEncryptedBackupToUri(navController.context, uri, pwd)
                            },
                            onRestoreBackup = { uri, pwd ->
                                reportsViewModel.restoreEncryptedBackupFromUri(navController.context, uri, pwd)
                            },
                            onBack = null
                        )
                    }
                }
            }
        }
    }

    if (showQuickSheet) {
        QuickTransactionSheet(
            accounts = accounts,
            parties = parties,
            currencyUnit = prefs.currencyUnit,
            initialTab = quickSheetInitialTab,
            onParseSentence = { mainViewModel.parsePersianSentence(it) },
            onSave = { kind, amt, accId, partyName, partyId, desc, dateMillis ->
                mainViewModel.saveQuickTransaction(kind, amt, accId, partyName, partyId, desc, dateMillis) {
                    showQuickSheet = false
                }
            },
            onDismiss = { showQuickSheet = false }
        )
    }
}
