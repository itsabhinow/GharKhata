package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MonthlyPoint(
    val label: String,
    val income: Double,
    val expense: Double,
    val savings: Double,
)

data class CategorySlice(
    val categoryName: String,
    val amount: Double,
    val colorHex: String,
    val budget: Double,
)

data class DashboardSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    val monthSavings: Double = 0.0,
    val totalSavings: Double = 0.0,
    val cashInHand: Double = 0.0,
    val bankBalance: Double = 0.0,
    val availableBalance: Double = 0.0,
    val monthlyBudget: Double = 50000.0,
    val remainingBudget: Double = 50000.0,
    val budgetUsedPercent: Float = 0f,
    val pendingBillsAmount: Double = 0.0,
    val overdueBillsCount: Int = 0,
    val borrowedRemaining: Double = 0.0,
    val lentRemaining: Double = 0.0,
    val totalGoalsSaved: Double = 0.0,
    val netWorth: Double = 0.0,
    val accountBalances: Map<String, Double> = emptyMap(),
    val categorySlices: List<CategorySlice> = emptyList(),
    val dailySpending: List<Pair<String, Double>> = emptyList(),
    val monthlyTrend: List<MonthlyPoint> = emptyList(),
    val yearIncome: Double = 0.0,
    val yearExpense: Double = 0.0,
)

class GharKhataViewModel(
    private val repository: GharKhataRepository,
    private val prefs: UserPreferences,
    private val currentUserId: String,
    displayName: String,
    email: String,
    photoUrl: String,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _undoTx = MutableStateFlow<Transaction?>(null)
    val undoTx: StateFlow<Transaction?> = _undoTx.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _ledgerMemberFilter = MutableStateFlow<String?>(null)
    val ledgerMemberFilter: StateFlow<String?> = _ledgerMemberFilter.asStateFlow()

    val language: StateFlow<String> = prefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

    val themeMode: StateFlow<ThemeMode> = prefs.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val profile: StateFlow<UserProfile?> = repository.observeProfile(currentUserId)
        .unwrapFirestoreErrors("profile")
        .map { (it as? UiState.Success)?.data }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val accountsState: StateFlow<UiState<List<Account>>> = repository.observeAccounts(currentUserId)
        .unwrapFirestoreErrors("accounts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val membersState: StateFlow<UiState<List<FamilyMember>>> = repository.observeMembers(currentUserId)
        .unwrapFirestoreErrors("familyMembers")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val categoriesState: StateFlow<UiState<List<Category>>> = repository.observeCategories(currentUserId)
        .unwrapFirestoreErrors("categories")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<Transaction>>> = repository.observeTransactions(currentUserId)
        .map { list -> list.sortedByDescending { it.txDateMillis } }
        .unwrapFirestoreErrors("transactions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val loansState: StateFlow<UiState<List<Loan>>> = repository.observeLoans(currentUserId)
        .unwrapFirestoreErrors("loans")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val billsState: StateFlow<UiState<List<RecurringBill>>> = repository.observeBills(currentUserId)
        .map { list -> list.sortedBy { it.nextDueMillis } }
        .unwrapFirestoreErrors("bills")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val goalsState: StateFlow<UiState<List<SavingsGoal>>> = repository.observeGoals(currentUserId)
        .unwrapFirestoreErrors("goals")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val accounts: StateFlow<List<Account>> = accountsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val members: StateFlow<List<FamilyMember>> = membersState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val categories: StateFlow<List<Category>> = categoriesState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactions: StateFlow<List<Transaction>> = transactionsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val loans: StateFlow<List<Loan>> = loansState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bills: StateFlow<List<RecurringBill>> = billsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val goals: StateFlow<List<SavingsGoal>> = goalsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        profile,
        accounts,
        categories,
        transactions,
        combine(loans, bills, goals) { l, b, g -> Triple(l, b, g) },
    ) { prof, accs, cats, txs, (lns, bls, gls) ->
        computeSummary(prof, accs, cats, txs, lns, bls, gls)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardSummary())

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(displayName, email, photoUrl)
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }

    private fun computeSummary(
        prof: UserProfile?,
        accs: List<Account>,
        cats: List<Category>,
        txs: List<Transaction>,
        lns: List<Loan>,
        bls: List<RecurringBill>,
        gls: List<SavingsGoal>,
    ): DashboardSummary {
        val now = Calendar.getInstance()
        val curMonth = now.get(Calendar.MONTH)
        val curYear = now.get(Calendar.YEAR)

        // Rule 18: Balance = Opening Balance + Income - Expenses + TransfersIn - TransfersOut
        val balanceMap = accs.associate { it.id to it.openingBalance }.toMutableMap()
        var totalIncome = 0.0
        var totalExpense = 0.0
        var monthIncome = 0.0
        var monthExpense = 0.0
        var yearIncome = 0.0
        var yearExpense = 0.0
        val monthCatTotals = mutableMapOf<String, Double>()

        val txCal = Calendar.getInstance()
        txs.forEach { tx ->
            txCal.timeInMillis = tx.txDateMillis
            val txMonth = txCal.get(Calendar.MONTH)
            val txYear = txCal.get(Calendar.YEAR)
            when (tx.type) {
                TransactionType.INCOME.name -> {
                    totalIncome += tx.amount
                    if (txYear == curYear) yearIncome += tx.amount
                    if (txYear == curYear && txMonth == curMonth) monthIncome += tx.amount
                    balanceMap[tx.accountId] = (balanceMap[tx.accountId] ?: 0.0) + tx.amount
                }
                TransactionType.EXPENSE.name -> {
                    totalExpense += tx.amount
                    if (txYear == curYear) yearExpense += tx.amount
                    if (txYear == curYear && txMonth == curMonth) {
                        monthExpense += tx.amount
                        monthCatTotals[tx.categoryName] = (monthCatTotals[tx.categoryName] ?: 0.0) + tx.amount
                    }
                    balanceMap[tx.accountId] = (balanceMap[tx.accountId] ?: 0.0) - tx.amount
                }
                TransactionType.TRANSFER.name -> {
                    // Transfers move balance between accounts ONLY — excluded from income/expense/budget!
                    balanceMap[tx.accountId] = (balanceMap[tx.accountId] ?: 0.0) - tx.amount
                    if (tx.toAccountId.isNotBlank()) {
                        balanceMap[tx.toAccountId] = (balanceMap[tx.toAccountId] ?: 0.0) + tx.amount
                    }
                }
            }
        }

        val cashInHand = accs.filter { it.accountType == AccountType.CASH.name }
            .sumOf { balanceMap[it.id] ?: it.openingBalance }
        val bankBalance = accs.filter { it.accountType != AccountType.CASH.name }
            .sumOf { balanceMap[it.id] ?: it.openingBalance }
        val availableBalance = cashInHand + bankBalance

        val monthlyBudget = prof?.overallMonthlyBudget ?: 50000.0
        val remainingBudget = monthlyBudget - monthExpense
        val budgetUsed = if (monthlyBudget > 0) (monthExpense / monthlyBudget).toFloat().coerceAtLeast(0f) else 0f

        val pendingBills = bls.filter { !it.paidCurrentCycle && it.billType != BillType.INCOME.name }
        val pendingBillsAmount = pendingBills.sumOf { it.amount }
        val overdueCount = pendingBills.count { it.nextDueMillis < System.currentTimeMillis() }

        val borrowedRemaining = lns.filter { it.direction == LoanDirection.BORROWED.name && it.status == LoanStatus.ACTIVE.name }
            .sumOf { it.remainingAmount }
        val lentRemaining = lns.filter { it.direction == LoanDirection.LENT.name && it.status == LoanStatus.ACTIVE.name }
            .sumOf { it.remainingAmount }
        val totalGoalsSaved = gls.sumOf { it.savedAmount }

        val netWorth = availableBalance + lentRemaining - borrowedRemaining

        val slices = monthCatTotals.entries
            .sortedByDescending { it.value }
            .map { (catName, amt) ->
                val cat = cats.firstOrNull { it.nameEn == catName || it.nameHi == catName }
                CategorySlice(
                    categoryName = catName,
                    amount = amt,
                    colorHex = cat?.colorHex ?: "#1E40AF",
                    budget = cat?.monthlyBudget ?: 0.0,
                )
            }

        // Last 14 days daily spending
        val dayFmt = SimpleDateFormat("dd", Locale.US)
        val dailyList = (13 downTo 0).map { daysAgo ->
            val dStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val dEnd = (dStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val spent = txs.filter {
                it.type == TransactionType.EXPENSE.name &&
                    it.txDateMillis >= dStart.timeInMillis && it.txDateMillis < dEnd.timeInMillis
            }.sumOf { it.amount }
            dayFmt.format(Date(dStart.timeInMillis)) to spent
        }

        // Last 6 months trend
        val mFmt = SimpleDateFormat("MMM", Locale.US)
        val trend = (5 downTo 0).map { back ->
            val mCal = Calendar.getInstance().apply { add(Calendar.MONTH, -back) }
            val m = mCal.get(Calendar.MONTH)
            val y = mCal.get(Calendar.YEAR)
            val inc = txs.filter {
                txCal.timeInMillis = it.txDateMillis
                it.type == TransactionType.INCOME.name && txCal.get(Calendar.MONTH) == m && txCal.get(Calendar.YEAR) == y
            }.sumOf { it.amount }
            val exp = txs.filter {
                txCal.timeInMillis = it.txDateMillis
                it.type == TransactionType.EXPENSE.name && txCal.get(Calendar.MONTH) == m && txCal.get(Calendar.YEAR) == y
            }.sumOf { it.amount }
            MonthlyPoint(mFmt.format(mCal.time), inc, exp, inc - exp)
        }

        return DashboardSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            monthSavings = monthIncome - monthExpense,
            totalSavings = totalIncome - totalExpense,
            cashInHand = cashInHand,
            bankBalance = bankBalance,
            availableBalance = availableBalance,
            monthlyBudget = monthlyBudget,
            remainingBudget = remainingBudget,
            budgetUsedPercent = budgetUsed,
            pendingBillsAmount = pendingBillsAmount,
            overdueBillsCount = overdueCount,
            borrowedRemaining = borrowedRemaining,
            lentRemaining = lentRemaining,
            totalGoalsSaved = totalGoalsSaved,
            netWorth = netWorth,
            accountBalances = balanceMap,
            categorySlices = slices,
            dailySpending = dailyList,
            monthlyTrend = trend,
            yearIncome = yearIncome,
            yearExpense = yearExpense,
        )
    }

    fun clearToast() { _toastMessage.value = null }
    fun clearUndo() { _undoTx.value = null }
    fun setLedgerMemberFilter(memberId: String?) { _ledgerMemberFilter.value = memberId }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefs.setLanguage(lang)
            repository.updateProfilePreferences(language = lang)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            repository.updateProfilePreferences(themeMode = mode)
        }
    }

    fun updateOverallBudget(budget: Double) {
        launchMutation("Monthly budget updated") {
            repository.updateProfilePreferences(overallMonthlyBudget = budget)
        }
    }

    fun saveTransaction(tx: Transaction, existingId: String? = null, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTransaction(tx, existingId)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = if (existingId == null) "Saved successfully" else "Updated successfully"
                onSaved()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save transaction"
            }
        }
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            val res = repository.deleteTransaction(tx.id)
            res.onSuccess { _undoTx.value = tx }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete" }
        }
    }

    fun undoDeleteTransaction() {
        val tx = _undoTx.value ?: return
        _undoTx.value = null
        saveTransaction(tx.copy(id = ""), null)
    }

    fun duplicateTransaction(tx: Transaction) {
        saveTransaction(
            tx.copy(
                id = "",
                title = "${tx.title} (Copy)",
                txDateMillis = System.currentTimeMillis(),
                sampleRecord = false,
            )
        )
    }

    fun saveAccount(account: Account, existingId: String? = null) =
        launchMutation(if (existingId == null) "Account added" else "Account updated") {
            repository.saveAccount(account, existingId)
        }

    fun deleteAccount(id: String) = launchMutation("Account deleted") { repository.deleteAccount(id) }

    fun saveMember(member: FamilyMember, existingId: String? = null) =
        launchMutation(if (existingId == null) "Member added" else "Member updated") {
            repository.saveMember(member, existingId)
        }

    fun deleteMember(id: String) = launchMutation("Member deleted") { repository.deleteMember(id) }

    fun saveCategory(cat: Category, existingId: String? = null) =
        launchMutation(if (existingId == null) "Category saved" else "Category updated") {
            repository.saveCategory(cat, existingId)
        }

    fun deleteCategory(id: String) = launchMutation("Category deleted") { repository.deleteCategory(id) }

    fun saveLoan(loan: Loan, existingId: String? = null) =
        launchMutation(if (existingId == null) "Loan recorded" else "Loan updated") {
            repository.saveLoan(loan, existingId)
        }

    fun recordLoanPayment(loan: Loan, amount: Double, note: String) {
        val newPaid = (loan.paidAmount + amount).coerceAtMost(loan.principalAmount)
        val newStatus = if (newPaid >= loan.principalAmount) LoanStatus.PAID_OFF.name else LoanStatus.ACTIVE.name
        val entry = "$amount|${System.currentTimeMillis()}|${note.ifBlank { "Payment" }}"
        val updated = loan.copy(
            paidAmount = newPaid,
            status = newStatus,
            paymentHistory = (listOf(entry) + loan.paymentHistory).take(60),
        )
        launchMutation("Payment recorded") { repository.saveLoan(updated, loan.id) }
    }

    fun deleteLoan(id: String) = launchMutation("Loan deleted") { repository.deleteLoan(id) }

    fun saveBill(bill: RecurringBill, existingId: String? = null) =
        launchMutation(if (existingId == null) "Bill added" else "Bill updated") {
            repository.saveBill(bill, existingId)
        }

    fun markBillPaidAndLog(bill: RecurringBill) {
        viewModelScope.launch {
            _isBusy.value = true
            val isInc = bill.billType == BillType.INCOME.name
            val member = members.value.firstOrNull()
            val tx = Transaction(
                title = bill.title,
                amount = bill.amount,
                type = if (isInc) TransactionType.INCOME.name else TransactionType.EXPENSE.name,
                categoryId = bill.categoryName.lowercase(Locale.US).replace(" ", "_"),
                categoryName = bill.categoryName,
                accountId = bill.accountId.ifBlank { accounts.value.firstOrNull()?.id ?: "" },
                accountName = bill.accountName.ifBlank { accounts.value.firstOrNull()?.name ?: "Account" },
                memberId = member?.id ?: "self",
                memberName = member?.name ?: "Family",
                paymentMethod = PaymentMethod.UPI.name,
                txDateMillis = System.currentTimeMillis(),
                notes = "Auto-logged from recurring ${bill.billType}",
            )
            repository.saveTransaction(tx)
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = bill.nextDueMillis.coerceAtLeast(System.currentTimeMillis())
                when (safeEnum(bill.frequency, BillFrequency.MONTHLY)) {
                    BillFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                    BillFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                    BillFrequency.QUARTERLY -> add(Calendar.MONTH, 3)
                    BillFrequency.YEARLY -> add(Calendar.YEAR, 1)
                }
            }
            val res = repository.saveBill(
                bill.copy(paidCurrentCycle = true, nextDueMillis = nextCal.timeInMillis),
                bill.id,
            )
            _isBusy.value = false
            res.onSuccess { _toastMessage.value = "Marked paid & added to ledger" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update bill" }
        }
    }

    fun deleteBill(id: String) = launchMutation("Bill deleted") { repository.deleteBill(id) }

    fun saveGoal(goal: SavingsGoal, existingId: String? = null) =
        launchMutation(if (existingId == null) "Goal created" else "Goal updated") {
            repository.saveGoal(goal, existingId)
        }

    fun addFundsToGoal(goal: SavingsGoal, amount: Double) {
        val updated = goal.copy(savedAmount = (goal.savedAmount + amount).coerceAtLeast(0.0))
        launchMutation("Funds added to ${goal.title}") { repository.saveGoal(updated, goal.id) }
    }

    fun deleteGoal(id: String) = launchMutation("Goal deleted") { repository.deleteGoal(id) }

    fun loadDemoData() = launchMutation("Demo family data loaded") { repository.loadDemoFamilyData() }

    fun removeDemoData() = launchMutation("All demo records removed") { repository.removeDemoFamilyData() }

    private fun launchMutation(successMsg: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Operation failed" }
        }
    }

    private companion object {
        const val TAG = "GharKhataVM"
    }
}
