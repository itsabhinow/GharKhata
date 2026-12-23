package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.core.AppStrings
import com.example.core.LocalAppStrings
import com.example.data.*
import com.example.ui.GharKhataViewModel
import com.example.ui.screens.*
import com.example.ui.theme.GharKhataTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GharKhataRoot()
        }
    }
}

@Composable
private fun GharKhataRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { UserPreferences(context.applicationContext) }
    val preAuthLang by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = "en")
    val preAuthTheme by prefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val isDark = when (preAuthTheme) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val strings = if (preAuthLang == "hi") AppStrings.Hindi else AppStrings.English

    CompositionLocalProvider(LocalAppStrings provides strings) {
        GharKhataTheme(darkTheme = isDark, isHindi = preAuthLang == "hi") {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    isHindi = preAuthLang == "hi",
                    onToggleLanguage = {
                        scope.launch { prefs.setLanguage(if (preAuthLang == "hi") "en" else "hi") }
                    },
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                )
            } else {
                key(user.uid) {
                    val vm: GharKhataViewModel = viewModel(
                        key = user.uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val dbId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(dbId)
                                GharKhataViewModel(
                                    repository = GharKhataRepository(db),
                                    prefs = UserPreferences(app),
                                    currentUserId = user.uid,
                                    displayName = user.displayName ?: "Family Head",
                                    email = user.email ?: "",
                                    photoUrl = user.photoUrl?.toString() ?: "",
                                )
                            }
                        },
                    )
                    GharKhataAppShell(
                        vm = vm,
                        userEmail = user.email ?: "",
                        userName = user.displayName ?: "Family",
                    )
                }
            }
        }
    }
}

private data class NavTab(
    val dest: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GharKhataAppShell(
    vm: GharKhataViewModel,
    userEmail: String,
    userName: String,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val summary by vm.dashboardSummary.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val ledgerMemberFilter by vm.ledgerMemberFilter.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val undoTx by vm.undoTx.collectAsStateWithLifecycle()

    var currentDest by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var showAddSheet by remember { mutableStateOf(false) }
    var addInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var addWithVoice by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    LaunchedEffect(undoTx) {
        undoTx?.let {
            val res = snackbarHostState.showSnackbar(
                message = s.deletedMsg,
                actionLabel = s.undo,
                duration = SnackbarDuration.Short,
            )
            if (res == SnackbarResult.ActionPerformed) vm.undoDeleteTransaction()
            else vm.clearUndo()
        }
    }

    if (currentDest != AppDestination.DASHBOARD) {
        BackHandler {
            currentDest = if (currentDest in listOf(
                    AppDestination.FAMILY, AppDestination.BUDGET, AppDestination.LOANS,
                    AppDestination.BILLS, AppDestination.GOALS, AppDestination.SETTINGS,
                )
            ) AppDestination.MORE else AppDestination.DASHBOARD
        }
    }

    val bottomTabs = listOf(
        NavTab(AppDestination.DASHBOARD, s.navDashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
        NavTab(AppDestination.TRANSACTIONS, s.navTransactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
        NavTab(AppDestination.ACCOUNTS, s.navAccounts, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        NavTab(AppDestination.REPORTS, s.navReports.substringBefore(" "), Icons.Rounded.Assessment, Icons.Outlined.Assessment),
        NavTab(AppDestination.MORE, s.navMore, Icons.Rounded.GridView, Icons.Outlined.GridView),
    )

    val topTitle = when (currentDest) {
        AppDestination.DASHBOARD -> s.appName
        AppDestination.TRANSACTIONS -> s.navTransactions
        AppDestination.ACCOUNTS -> s.navAccounts
        AppDestination.FAMILY -> s.navFamily
        AppDestination.BUDGET -> s.navBudget
        AppDestination.LOANS -> s.navLoans
        AppDestination.BILLS -> s.navBills
        AppDestination.GOALS -> s.navGoals
        AppDestination.REPORTS -> s.navReports
        AppDestination.SETTINGS -> s.navSettings
        AppDestination.MORE -> s.navMore
    }

    val isSecondarySubPage = currentDest in listOf(
        AppDestination.FAMILY, AppDestination.BUDGET, AppDestination.LOANS,
        AppDestination.BILLS, AppDestination.GOALS, AppDestination.SETTINGS,
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    header = {
                        FloatingActionButton(
                            onClick = {
                                editingTx = null
                                addInitialType = TransactionType.EXPENSE
                                addWithVoice = false
                                showAddSheet = true
                            },
                            modifier = Modifier.padding(top = 8.dp).testTag("rail_add_fab"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = s.navAdd)
                        }
                    },
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentDest == tab.dest || (tab.dest == AppDestination.MORE && isSecondarySubPage)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentDest = tab.dest },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    if (currentDest != AppDestination.DASHBOARD) {
                        TopAppBar(
                            title = { Text(topTitle, fontWeight = FontWeight.Bold) },
                            navigationIcon = {
                                if (isSecondarySubPage) {
                                    IconButton(onClick = { currentDest = AppDestination.MORE }) {
                                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                                    }
                                }
                            },
                            actions = {
                                if (currentDest == AppDestination.TRANSACTIONS || currentDest == AppDestination.DASHBOARD) {
                                    IconButton(onClick = { currentDest = AppDestination.SETTINGS }) {
                                        Icon(Icons.Rounded.Settings, contentDescription = s.navSettings)
                                    }
                                }
                            },
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (!useRail && currentDest in listOf(AppDestination.DASHBOARD, AppDestination.TRANSACTIONS)) {
                        FloatingActionButton(
                            onClick = {
                                editingTx = null
                                addInitialType = TransactionType.EXPENSE
                                addWithVoice = false
                                showAddSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("main_add_fab"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = s.navAdd)
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            bottomTabs.forEach { tab ->
                                val selected = currentDest == tab.dest || (tab.dest == AppDestination.MORE && isSecondarySubPage)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDest = tab.dest },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.dest.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                AnimatedContent(
                    targetState = currentDest,
                    modifier = Modifier.padding(innerPadding).fillMaxSize(),
                    label = "screen_switch",
                ) { dest ->
                    when (dest) {
                        AppDestination.DASHBOARD -> DashboardScreen(
                            summary = summary,
                            recentTransactions = transactions,
                            displayName = profile?.displayName?.ifBlank { userName } ?: userName,
                            isSampleData = profile?.sampleDataSeeded == true,
                            onQuickAddIncome = {
                                editingTx = null; addInitialType = TransactionType.INCOME; addWithVoice = false; showAddSheet = true
                            },
                            onQuickAddExpense = {
                                editingTx = null; addInitialType = TransactionType.EXPENSE; addWithVoice = false; showAddSheet = true
                            },
                            onQuickTransfer = {
                                editingTx = null; addInitialType = TransactionType.TRANSFER; addWithVoice = false; showAddSheet = true
                            },
                            onVoiceEntry = {
                                editingTx = null; addInitialType = TransactionType.EXPENSE; addWithVoice = true; showAddSheet = true
                            },
                            onSeeAllTransactions = { currentDest = AppDestination.TRANSACTIONS },
                            onTransactionClick = { tx -> editingTx = tx; addWithVoice = false; showAddSheet = true },
                            onOpenBudget = { currentDest = AppDestination.BUDGET },
                            onOpenBills = { currentDest = AppDestination.BILLS },
                            onOpenLoans = { currentDest = AppDestination.LOANS },
                            onOpenGoals = { currentDest = AppDestination.GOALS },
                            onLoadDemoData = { vm.loadDemoData() },
                            onToggleLanguage = { vm.setLanguage(if (language == "hi") "en" else "hi") },
                        )

                        AppDestination.TRANSACTIONS -> TransactionsScreen(
                            transactions = transactions,
                            accounts = accounts,
                            members = members,
                            categories = categories,
                            initialMemberFilter = ledgerMemberFilter,
                            onClearMemberFilter = { vm.setLedgerMemberFilter(null) },
                            onEdit = { tx -> editingTx = tx; addWithVoice = false; showAddSheet = true },
                            onDuplicate = { vm.duplicateTransaction(it) },
                            onDelete = { vm.deleteTransaction(it) },
                            onAddClick = { editingTx = null; addInitialType = TransactionType.EXPENSE; addWithVoice = false; showAddSheet = true },
                        )

                        AppDestination.ACCOUNTS -> AccountsScreen(
                            accounts = accounts,
                            balances = summary.accountBalances,
                            onSaveAccount = { acc, id -> vm.saveAccount(acc, id) },
                            onDeleteAccount = { vm.deleteAccount(it) },
                            onTransferClick = {
                                editingTx = null; addInitialType = TransactionType.TRANSFER; addWithVoice = false; showAddSheet = true
                            },
                        )

                        AppDestination.FAMILY -> FamilyMembersScreen(
                            members = members,
                            transactions = transactions,
                            onSaveMember = { mem, id -> vm.saveMember(mem, id) },
                            onDeleteMember = { vm.deleteMember(it) },
                            onFilterByMember = { memId ->
                                vm.setLedgerMemberFilter(memId)
                                currentDest = AppDestination.TRANSACTIONS
                            },
                        )

                        AppDestination.BUDGET -> BudgetAndCategoriesScreen(
                            summary = summary,
                            categories = categories,
                            transactions = transactions,
                            onUpdateOverallBudget = { vm.updateOverallBudget(it) },
                            onSaveCategory = { cat, id -> vm.saveCategory(cat, id) },
                            onDeleteCategory = { vm.deleteCategory(it) },
                        )

                        AppDestination.LOANS -> LoansScreen(
                            loans = loans,
                            onSaveLoan = { l, id -> vm.saveLoan(l, id) },
                            onRecordPayment = { l, amt, note -> vm.recordLoanPayment(l, amt, note) },
                            onDeleteLoan = { vm.deleteLoan(it) },
                        )

                        AppDestination.BILLS -> BillsScreen(
                            bills = bills,
                            accounts = accounts,
                            onSaveBill = { b, id -> vm.saveBill(b, id) },
                            onMarkPaid = { vm.markBillPaidAndLog(it) },
                            onDeleteBill = { vm.deleteBill(it) },
                        )

                        AppDestination.GOALS -> GoalsScreen(
                            goals = goals,
                            summary = summary,
                            onSaveGoal = { g, id -> vm.saveGoal(g, id) },
                            onAddFunds = { g, amt -> vm.addFundsToGoal(g, amt) },
                            onDeleteGoal = { vm.deleteGoal(it) },
                        )

                        AppDestination.REPORTS -> ReportsScreen(
                            transactions = transactions,
                            summary = summary,
                        )

                        AppDestination.MORE -> MoreHubScreen(
                            onNavigate = { currentDest = it },
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            email = userEmail,
                            displayName = profile?.displayName?.ifBlank { userName } ?: userName,
                            language = language,
                            themeMode = themeMode,
                            sampleDataSeeded = profile?.sampleDataSeeded == true,
                            accounts = accounts,
                            members = members,
                            transactions = transactions,
                            loans = loans,
                            bills = bills,
                            goals = goals,
                            onLanguageChange = { vm.setLanguage(it) },
                            onThemeChange = { vm.setThemeMode(it) },
                            onLoadDemo = { vm.loadDemoData() },
                            onRemoveDemo = { vm.removeDemoData() },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddTransactionSheet(
            initialType = addInitialType,
            startWithVoice = addWithVoice,
            editing = editingTx,
            accounts = accounts,
            members = members,
            categories = categories,
            onDismiss = { showAddSheet = false; editingTx = null },
            onSave = { tx, id ->
                vm.saveTransaction(tx, id) {
                    showAddSheet = false
                    editingTx = null
                }
            },
        )
    }
}
