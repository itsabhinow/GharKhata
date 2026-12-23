package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class GharKhataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        uid: String,
        collection: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collection"
        emitAll(
            userDoc(uid).collection(collection)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAccounts(uid: String): Flow<List<Account>> =
        observeSubcollection(uid, "accounts", Account::class.java)

    fun observeMembers(uid: String): Flow<List<FamilyMember>> =
        observeSubcollection(uid, "familyMembers", FamilyMember::class.java)

    fun observeCategories(uid: String): Flow<List<Category>> =
        observeSubcollection(uid, "categories", Category::class.java)

    fun observeTransactions(uid: String): Flow<List<Transaction>> =
        observeSubcollection(uid, "transactions", Transaction::class.java)

    fun observeLoans(uid: String): Flow<List<Loan>> =
        observeSubcollection(uid, "loans", Loan::class.java)

    fun observeBills(uid: String): Flow<List<RecurringBill>> =
        observeSubcollection(uid, "bills", RecurringBill::class.java)

    fun observeGoals(uid: String): Flow<List<SavingsGoal>> =
        observeSubcollection(uid, "goals", SavingsGoal::class.java)

    private fun cleanOptional(map: Map<String, Any?>): Map<String, Any> {
        val result = mutableMapOf<String, Any>()
        map.forEach { (k, v) ->
            when (v) {
                null -> Unit
                is String -> if (v.isNotEmpty()) result[k] = v
                else -> result[k] = v
            }
        }
        return result
    }

    suspend fun ensureUserInitialized(displayName: String, email: String, photoUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = cleanOptional(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.ifBlank { "Family Ledger" }.take(100),
                        "email" to email.take(160),
                        "photoUrl" to photoUrl.take(500),
                        "language" to "en",
                        "themeMode" to ThemeMode.SYSTEM.name,
                        "overallMonthlyBudget" to 50000.0,
                        "currency" to "INR",
                        "sampleDataSeeded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                docRef.set(payload).await()
            }
            // Seed default 32 bilingual categories if none exist
            val cats = docRef.collection("categories").limit(1).get().await()
            if (cats.isEmpty) {
                val batch = db.batch()
                DefaultCategories.all.forEach { seed ->
                    val catRef = docRef.collection("categories").document(seed.id)
                    batch.set(
                        catRef,
                        mapOf(
                            "userId" to uid,
                            "nameEn" to seed.nameEn,
                            "nameHi" to seed.nameHi,
                            "type" to seed.type.name,
                            "iconName" to seed.icon,
                            "colorHex" to seed.color,
                            "monthlyBudget" to seed.budget,
                            "subcategories" to seed.subs,
                            "favorite" to seed.favorite,
                            "defaultCategory" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            // Ensure at least Cash Wallet exists
            val accs = docRef.collection("accounts").limit(1).get().await()
            if (accs.isEmpty) {
                docRef.collection("accounts").document("acc_cash_wallet").set(
                    mapOf(
                        "userId" to uid,
                        "name" to "Cash Wallet",
                        "accountType" to AccountType.CASH.name,
                        "openingBalance" to 0.0,
                        "colorHex" to "#10B981",
                        "iconName" to "AccountBalanceWallet",
                        "sampleRecord" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            // Ensure at least primary Admin member exists
            val mems = docRef.collection("familyMembers").limit(1).get().await()
            if (mems.isEmpty) {
                docRef.collection("familyMembers").document("mem_primary_admin").set(
                    mapOf(
                        "userId" to uid,
                        "name" to displayName.ifBlank { "Family Head" }.take(80),
                        "relationship" to "Self",
                        "role" to MemberRole.ADMIN.name,
                        "monthlyIncome" to 0.0,
                        "avatarColorHex" to "#0A1E3D",
                        "sampleRecord" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        language: String? = null,
        themeMode: ThemeMode? = null,
        overallMonthlyBudget: Double? = null,
        sampleDataSeeded: Boolean? = null,
    ): Result<Unit> = runWrite(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "none"}") { uid ->
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (language != null) updates["language"] = if (language == "hi") "hi" else "en"
        if (themeMode != null) updates["themeMode"] = themeMode.name
        if (overallMonthlyBudget != null) updates["overallMonthlyBudget"] = overallMonthlyBudget.coerceIn(0.0, 1_000_000_000.0)
        if (sampleDataSeeded != null) updates["sampleDataSeeded"] = sampleDataSeeded
        userDoc(uid).update(updates).await()
    }

    // --- Transactions ---
    suspend fun saveTransaction(tx: Transaction, existingId: String? = null): Result<String> =
        runWriteWithId(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "transactions") { uid ->
            val col = userDoc(uid).collection("transactions")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "title" to tx.title.trim().take(120),
                    "amount" to tx.amount.coerceIn(0.01, 1_000_000_000.0),
                    "type" to tx.type,
                    "categoryId" to tx.categoryId.take(128),
                    "categoryName" to tx.categoryName.take(80),
                    "subcategory" to tx.subcategory.take(60),
                    "accountId" to tx.accountId.take(128),
                    "accountName" to tx.accountName.take(80),
                    "toAccountId" to tx.toAccountId.take(128),
                    "toAccountName" to tx.toAccountName.take(80),
                    "memberId" to tx.memberId.take(128),
                    "memberName" to tx.memberName.take(80),
                    "paymentMethod" to tx.paymentMethod,
                    "txDateMillis" to (if (tx.txDateMillis > 0L) tx.txDateMillis else System.currentTimeMillis()),
                    "partyName" to tx.partyName.take(100),
                    "description" to tx.description.take(300),
                    "notes" to tx.notes.take(400),
                    "receiptUri" to tx.receiptUri.take(500),
                    "sampleRecord" to tx.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                val createPayload = common.toMutableMap().apply {
                    put("userId", uid)
                    put("categoryId", tx.categoryId.ifBlank { "other" }.take(128))
                    put("categoryName", tx.categoryName.ifBlank { "Other" }.take(80))
                    put("accountId", tx.accountId.take(128))
                    put("accountName", tx.accountName.take(80))
                    put("memberId", tx.memberId.take(128))
                    put("memberName", tx.memberName.take(80))
                    put("createdAt", FieldValue.serverTimestamp())
                }
                ref.set(createPayload).await()
            } else {
                // Preserve required keys on update
                val updatePayload = common.toMutableMap().apply {
                    put("categoryId", tx.categoryId.ifBlank { "other" }.take(128))
                    put("categoryName", tx.categoryName.ifBlank { "Other" }.take(80))
                    put("accountId", tx.accountId.take(128))
                    put("accountName", tx.accountName.take(80))
                    put("memberId", tx.memberId.take(128))
                    put("memberName", tx.memberName.take(80))
                }
                ref.update(updatePayload).await()
            }
            ref.id
        }

    suspend fun deleteTransaction(txId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "transactions/$txId") { uid ->
            userDoc(uid).collection("transactions").document(txId).delete().await()
        }

    // --- Accounts ---
    suspend fun saveAccount(account: Account, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "accounts") { uid ->
            val col = userDoc(uid).collection("accounts")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "name" to account.name.trim().take(80),
                    "accountType" to account.accountType,
                    "openingBalance" to account.openingBalance.coerceIn(-1_000_000_000.0, 1_000_000_000.0),
                    "bankName" to account.bankName.take(80),
                    "accountLast4" to account.accountLast4.take(8),
                    "colorHex" to account.colorHex.take(12),
                    "iconName" to account.iconName.take(40),
                    "sampleRecord" to account.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                ref.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(common).await()
            }
        }

    suspend fun deleteAccount(accountId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "accounts/$accountId") { uid ->
            userDoc(uid).collection("accounts").document(accountId).delete().await()
        }

    // --- Family Members ---
    suspend fun saveMember(member: FamilyMember, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "familyMembers") { uid ->
            val col = userDoc(uid).collection("familyMembers")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "name" to member.name.trim().take(80),
                    "relationship" to member.relationship.trim().ifBlank { "Member" }.take(60),
                    "role" to member.role,
                    "monthlyIncome" to member.monthlyIncome.coerceIn(0.0, 1_000_000_000.0),
                    "avatarColorHex" to member.avatarColorHex.take(12),
                    "photoUri" to member.photoUri.take(500),
                    "sampleRecord" to member.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                ref.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(common).await()
            }
        }

    suspend fun deleteMember(memberId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "familyMembers/$memberId") { uid ->
            userDoc(uid).collection("familyMembers").document(memberId).delete().await()
        }

    // --- Categories ---
    suspend fun saveCategory(cat: Category, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "categories") { uid ->
            val col = userDoc(uid).collection("categories")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val payload = mapOf(
                "nameEn" to cat.nameEn.trim().take(80),
                "nameHi" to cat.nameHi.trim().ifBlank { cat.nameEn.trim() }.take(80),
                "type" to cat.type,
                "iconName" to cat.iconName.take(40),
                "colorHex" to cat.colorHex.take(12),
                "monthlyBudget" to cat.monthlyBudget.coerceIn(0.0, 1_000_000_000.0),
                "subcategories" to cat.subcategories.take(30).map { it.take(60) },
                "favorite" to cat.favorite,
                "defaultCategory" to cat.defaultCategory,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (existingId.isNullOrBlank()) {
                ref.set(payload + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(payload).await()
            }
        }

    suspend fun deleteCategory(categoryId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "categories/$categoryId") { uid ->
            userDoc(uid).collection("categories").document(categoryId).delete().await()
        }

    // --- Loans ---
    suspend fun saveLoan(loan: Loan, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "loans") { uid ->
            val col = userDoc(uid).collection("loans")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "partyName" to loan.partyName.trim().take(100),
                    "direction" to loan.direction,
                    "principalAmount" to loan.principalAmount.coerceIn(0.01, 1_000_000_000.0),
                    "interestRate" to loan.interestRate.coerceIn(0.0, 100.0),
                    "paidAmount" to loan.paidAmount.coerceIn(0.0, 1_000_000_000.0),
                    "emiAmount" to loan.emiAmount.coerceIn(0.0, 1_000_000_000.0),
                    "loanDateMillis" to (if (loan.loanDateMillis > 0L) loan.loanDateMillis else System.currentTimeMillis()),
                    "dueDateMillis" to (if (loan.dueDateMillis > 0L) loan.dueDateMillis else System.currentTimeMillis()),
                    "status" to loan.status,
                    "notes" to loan.notes.take(400),
                    "paymentHistory" to loan.paymentHistory.take(60).map { it.take(200) },
                    "sampleRecord" to loan.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                ref.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(common).await()
            }
        }

    suspend fun deleteLoan(loanId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "loans/$loanId") { uid ->
            userDoc(uid).collection("loans").document(loanId).delete().await()
        }

    // --- Recurring Bills ---
    suspend fun saveBill(bill: RecurringBill, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "bills") { uid ->
            val col = userDoc(uid).collection("bills")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "title" to bill.title.trim().take(100),
                    "amount" to bill.amount.coerceIn(0.01, 1_000_000_000.0),
                    "categoryName" to bill.categoryName.ifBlank { "Bills" }.take(80),
                    "accountId" to bill.accountId.take(128),
                    "accountName" to bill.accountName.take(80),
                    "frequency" to bill.frequency,
                    "dueDayOfMonth" to bill.dueDayOfMonth.coerceIn(1, 31),
                    "nextDueMillis" to (if (bill.nextDueMillis > 0L) bill.nextDueMillis else System.currentTimeMillis()),
                    "billType" to bill.billType,
                    "paidCurrentCycle" to bill.paidCurrentCycle,
                    "reminderEnabled" to bill.reminderEnabled,
                    "notes" to bill.notes.take(300),
                    "sampleRecord" to bill.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                ref.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(common).await()
            }
        }

    suspend fun deleteBill(billId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "bills/$billId") { uid ->
            userDoc(uid).collection("bills").document(billId).delete().await()
        }

    // --- Savings Goals ---
    suspend fun saveGoal(goal: SavingsGoal, existingId: String? = null): Result<Unit> =
        runWrite(if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "goals") { uid ->
            val col = userDoc(uid).collection("goals")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            val common = cleanOptional(
                mapOf(
                    "title" to goal.title.trim().take(100),
                    "targetAmount" to goal.targetAmount.coerceIn(0.01, 1_000_000_000.0),
                    "savedAmount" to goal.savedAmount.coerceIn(0.0, 1_000_000_000.0),
                    "targetDateMillis" to (if (goal.targetDateMillis > 0L) goal.targetDateMillis else System.currentTimeMillis() + 86400000L * 180),
                    "category" to goal.category,
                    "notes" to goal.notes.take(300),
                    "sampleRecord" to goal.sampleRecord,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (existingId.isNullOrBlank()) {
                ref.set(common + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(common).await()
            }
        }

    suspend fun deleteGoal(goalId: String): Result<Unit> =
        runWrite(OperationType.DELETE, "goals/$goalId") { uid ->
            userDoc(uid).collection("goals").document(goalId).delete().await()
        }

    // --- Demo / Sample Data Seeding & One-Tap Removal ---
    suspend fun loadDemoFamilyData(): Result<Unit> = runWrite(OperationType.WRITE, "demo_seed") { uid ->
        val batch = db.batch()
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val cal = Calendar.getInstance()

        // Accounts
        val demoAccounts = listOf(
            Account(id = "demo_acc_sbi", name = "SBI Savings", accountType = "BANK", openingBalance = 145000.0, bankName = "State Bank of India", accountLast4 = "4821", colorHex = "#1E40AF", iconName = "AccountBalance", sampleRecord = true),
            Account(id = "demo_acc_hdfc", name = "HDFC Family Account", accountType = "BANK", openingBalance = 92000.0, bankName = "HDFC Bank", accountLast4 = "9104", colorHex = "#0A1E3D", iconName = "AccountBalance", sampleRecord = true),
            Account(id = "demo_acc_bob", name = "Bank of Baroda", accountType = "BANK", openingBalance = 38500.0, bankName = "Bank of Baroda", accountLast4 = "2209", colorHex = "#EA580C", iconName = "AccountBalance", sampleRecord = true),
            Account(id = "demo_acc_upi", name = "UPI Wallet", accountType = "UPI", openingBalance = 14000.0, bankName = "PhonePe / GPay", colorHex = "#7C3AED", iconName = "QrCode2", sampleRecord = true),
        )
        demoAccounts.forEach { a ->
            batch.set(
                userDoc(uid).collection("accounts").document(a.id),
                cleanOptional(
                    mapOf(
                        "userId" to uid, "name" to a.name, "accountType" to a.accountType,
                        "openingBalance" to a.openingBalance, "bankName" to a.bankName,
                        "accountLast4" to a.accountLast4, "colorHex" to a.colorHex, "iconName" to a.iconName,
                        "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            )
        }

        // Members
        val demoMembers = listOf(
            FamilyMember(id = "demo_mem_rajesh", name = "Rajesh Sharma", relationship = "Father", role = "ADMIN", monthlyIncome = 85000.0, avatarColorHex = "#0A1E3D", sampleRecord = true),
            FamilyMember(id = "demo_mem_sunita", name = "Sunita Sharma", relationship = "Mother", role = "ADMIN", monthlyIncome = 32000.0, avatarColorHex = "#10B981", sampleRecord = true),
            FamilyMember(id = "demo_mem_aarav", name = "Aarav Sharma", relationship = "Son", role = "MEMBER", monthlyIncome = 0.0, avatarColorHex = "#1E40AF", sampleRecord = true),
        )
        demoMembers.forEach { m ->
            batch.set(
                userDoc(uid).collection("familyMembers").document(m.id),
                mapOf(
                    "userId" to uid, "name" to m.name, "relationship" to m.relationship, "role" to m.role,
                    "monthlyIncome" to m.monthlyIncome, "avatarColorHex" to m.avatarColorHex,
                    "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }

        // Transactions across current month and previous 2 months for rich charts
        fun monthOffset(monthsBack: Int, dayOfMonth: Int): Long {
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -monthsBack)
            c.set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceAtMost(c.getActualMaximum(Calendar.DAY_OF_MONTH)))
            return c.timeInMillis
        }
        val demoTx = listOf(
            Triple("demo_tx_1", "Monthly Salary", listOf(85000.0, "INCOME", "inc_salary", "Salary", "demo_acc_sbi", "SBI Savings", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(0, 1))),
            Triple("demo_tx_2", "Boutique Earnings", listOf(32000.0, "INCOME", "inc_business", "Business Income", "demo_acc_hdfc", "HDFC Family Account", "demo_mem_sunita", "Sunita Sharma", "UPI", monthOffset(0, 4))),
            Triple("demo_tx_3", "Monthly Ration (D-Mart)", listOf(8650.0, "EXPENSE", "exp_grocery", "Grocery & Ration", "demo_acc_hdfc", "HDFC Family Account", "demo_mem_sunita", "Sunita Sharma", "UPI", monthOffset(0, 3))),
            Triple("demo_tx_4", "House Rent", listOf(15000.0, "EXPENSE", "exp_rent", "House Rent", "demo_acc_sbi", "SBI Savings", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(0, 5))),
            Triple("demo_tx_5", "School Fees Q4", listOf(7200.0, "EXPENSE", "exp_edu", "Education & School Fees", "demo_acc_hdfc", "HDFC Family Account", "demo_mem_rajesh", "Rajesh Sharma", "DEBIT_CARD", monthOffset(0, 6))),
            Triple("demo_tx_6", "Electricity Bill", listOf(2840.0, "EXPENSE", "exp_electricity", "Electricity Bill", "demo_acc_upi", "UPI Wallet", "demo_mem_rajesh", "Rajesh Sharma", "UPI", monthOffset(0, 8))),
            Triple("demo_tx_7", "Vegetables & Fruits", listOf(1450.0, "EXPENSE", "exp_veg", "Vegetables & Fruits", "acc_cash_wallet", "Cash Wallet", "demo_mem_sunita", "Sunita Sharma", "CASH", now - day * 2)),
            Triple("demo_tx_8", "Milk & Dairy Monthly", listOf(2400.0, "EXPENSE", "exp_milk", "Milk & Dairy", "demo_acc_upi", "UPI Wallet", "demo_mem_sunita", "Sunita Sharma", "UPI", now - day * 4)),
            Triple("demo_tx_9", "Petrol Refill", listOf(2500.0, "EXPENSE", "exp_fuel", "Petrol & Diesel", "demo_acc_bob", "Bank of Baroda", "demo_mem_rajesh", "Rajesh Sharma", "CREDIT_CARD", now - day * 1)),
            Triple("demo_tx_10", "Family Dinner", listOf(1850.0, "EXPENSE", "exp_food", "Restaurant & Food", "demo_acc_upi", "UPI Wallet", "demo_mem_aarav", "Aarav Sharma", "UPI", now - day * 3)),
            Triple("demo_tx_11", "Pharmacy & Checkup", listOf(1320.0, "EXPENSE", "exp_medical", "Medical & Medicines", "demo_acc_sbi", "SBI Savings", "demo_mem_sunita", "Sunita Sharma", "UPI", now - day * 5)),
            Triple("demo_tx_12", "LPG Gas Cylinder", listOf(960.0, "EXPENSE", "exp_gas", "Gas Cylinder", "acc_cash_wallet", "Cash Wallet", "demo_mem_sunita", "Sunita Sharma", "CASH", now - day * 6)),
            Triple("demo_tx_13", "Internet Fiber Plan", listOf(825.0, "EXPENSE", "exp_internet", "Internet Bill", "demo_acc_upi", "UPI Wallet", "demo_mem_rajesh", "Rajesh Sharma", "UPI", now - day * 7)),
            Triple("demo_tx_14", "Last Month Salary", listOf(85000.0, "INCOME", "inc_salary", "Salary", "demo_acc_sbi", "SBI Savings", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(1, 1))),
            Triple("demo_tx_15", "Last Month Freelance", listOf(18000.0, "INCOME", "inc_freelance", "Freelancing", "demo_acc_hdfc", "HDFC Family Account", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(1, 12))),
            Triple("demo_tx_16", "Last Month Household", listOf(42500.0, "EXPENSE", "exp_grocery", "Grocery & Ration", "demo_acc_hdfc", "HDFC Family Account", "demo_mem_sunita", "Sunita Sharma", "UPI", monthOffset(1, 10))),
            Triple("demo_tx_17", "Prev Month Salary", listOf(82000.0, "INCOME", "inc_salary", "Salary", "demo_acc_sbi", "SBI Savings", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(2, 1))),
            Triple("demo_tx_18", "Prev Month Expenses", listOf(39800.0, "EXPENSE", "exp_rent", "House Rent", "demo_acc_sbi", "SBI Savings", "demo_mem_rajesh", "Rajesh Sharma", "BANK_TRANSFER", monthOffset(2, 14))),
        )
        demoTx.forEach { (id, title, vals) ->
            batch.set(
                userDoc(uid).collection("transactions").document(id),
                mapOf(
                    "userId" to uid, "title" to title, "amount" to vals[0], "type" to vals[1],
                    "categoryId" to vals[2], "categoryName" to vals[3], "accountId" to vals[4],
                    "accountName" to vals[5], "memberId" to vals[6], "memberName" to vals[7],
                    "paymentMethod" to vals[8], "txDateMillis" to vals[9],
                    "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        // Internal transfer (excluded from income & expenses)
        batch.set(
            userDoc(uid).collection("transactions").document("demo_tx_transfer"),
            mapOf(
                "userId" to uid, "title" to "ATM Cash Withdrawal", "amount" to 5000.0, "type" to "TRANSFER",
                "categoryId" to "transfer", "categoryName" to "Internal Transfer",
                "accountId" to "demo_acc_sbi", "accountName" to "SBI Savings",
                "toAccountId" to "acc_cash_wallet", "toAccountName" to "Cash Wallet",
                "memberId" to "demo_mem_rajesh", "memberName" to "Rajesh Sharma",
                "paymentMethod" to "BANK_TRANSFER", "txDateMillis" to (now - day * 3),
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Loans
        batch.set(
            userDoc(uid).collection("loans").document("demo_loan_home"),
            mapOf(
                "userId" to uid, "partyName" to "HDFC Home Loan", "direction" to "BORROWED",
                "principalAmount" to 2400000.0, "interestRate" to 8.6, "paidAmount" to 520000.0, "emiAmount" to 22500.0,
                "loanDateMillis" to (now - day * 400), "dueDateMillis" to (now + day * 3650), "status" to "ACTIVE",
                "notes" to "Joint home loan", "paymentHistory" to listOf("22500|${now - day * 25}|Monthly EMI"),
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            userDoc(uid).collection("loans").document("demo_loan_lent"),
            mapOf(
                "userId" to uid, "partyName" to "Amit Verma (Cousin)", "direction" to "LENT",
                "principalAmount" to 50000.0, "interestRate" to 0.0, "paidAmount" to 15000.0, "emiAmount" to 0.0,
                "loanDateMillis" to (now - day * 90), "dueDateMillis" to (now + day * 60), "status" to "ACTIVE",
                "notes" to "Friendly family help", "paymentHistory" to listOf("15000|${now - day * 30}|Part repayment"),
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Bills
        batch.set(
            userDoc(uid).collection("bills").document("demo_bill_elec"),
            mapOf(
                "userId" to uid, "title" to "Electricity Bill", "amount" to 2850.0, "categoryName" to "Electricity Bill",
                "accountId" to "demo_acc_upi", "accountName" to "UPI Wallet", "frequency" to "MONTHLY", "dueDayOfMonth" to 28,
                "nextDueMillis" to (now + day * 3), "billType" to "BILL", "paidCurrentCycle" to false, "reminderEnabled" to true,
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            userDoc(uid).collection("bills").document("demo_bill_emi"),
            mapOf(
                "userId" to uid, "title" to "Home Loan EMI", "amount" to 22500.0, "categoryName" to "EMI & Loan Payment",
                "accountId" to "demo_acc_hdfc", "accountName" to "HDFC Family Account", "frequency" to "MONTHLY", "dueDayOfMonth" to 5,
                "nextDueMillis" to (now - day * 1), "billType" to "EMI", "paidCurrentCycle" to false, "reminderEnabled" to true,
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        // Savings Goals
        batch.set(
            userDoc(uid).collection("goals").document("demo_goal_emg"),
            mapOf(
                "userId" to uid, "title" to "Emergency Fund", "targetAmount" to 300000.0, "savedAmount" to 165000.0,
                "targetDateMillis" to (now + day * 240), "category" to "EMERGENCY", "notes" to "6 months family buffer",
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            userDoc(uid).collection("goals").document("demo_goal_edu"),
            mapOf(
                "userId" to uid, "title" to "Aarav Higher Education", "targetAmount" to 800000.0, "savedAmount" to 240000.0,
                "targetDateMillis" to (now + day * 900), "category" to "EDUCATION", "notes" to "Engineering college fund",
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            userDoc(uid).collection("goals").document("demo_goal_car"),
            mapOf(
                "userId" to uid, "title" to "Family SUV", "targetAmount" to 1200000.0, "savedAmount" to 310000.0,
                "targetDateMillis" to (now + day * 540), "category" to "CAR", "notes" to "Upgrade car",
                "sampleRecord" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        batch.update(userDoc(uid), mapOf("sampleDataSeeded" to true, "overallMonthlyBudget" to 65000.0, "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    suspend fun removeDemoFamilyData(): Result<Unit> = runWrite(OperationType.DELETE, "demo_cleanup") { uid ->
        val collections = listOf("transactions", "accounts", "familyMembers", "loans", "bills", "goals")
        val batch = db.batch()
        var ops = 0
        for (colName in collections) {
            val snap = userDoc(uid).collection(colName).whereEqualTo("sampleRecord", true).get().await()
            for (doc in snap.documents) {
                batch.delete(doc.reference)
                ops++
            }
        }
        batch.update(userDoc(uid), mapOf("sampleDataSeeded" to false, "updatedAt" to FieldValue.serverTimestamp()))
        ops++
        if (ops > 0) batch.commit().await()
    }

    private suspend fun runWrite(op: OperationType, relPath: String, block: suspend (String) -> Unit): Result<Unit> {
        val uid = auth.currentUser?.uid
        val fullPath = "users/${uid ?: "unauthenticated"}/$relPath"
        return try {
            val verifiedUid = requireUserId()
            block(verifiedUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }

    private suspend fun runWriteWithId(op: OperationType, relPath: String, block: suspend (String) -> String): Result<String> {
        val uid = auth.currentUser?.uid
        val fullPath = "users/${uid ?: "unauthenticated"}/$relPath"
        return try {
            val verifiedUid = requireUserId()
            Result.success(block(verifiedUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }
}
