package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AccountType { CASH, BANK, UPI, WALLET }
enum class MemberRole { ADMIN, MEMBER }
enum class CategoryType { INCOME, EXPENSE }
enum class TransactionType { INCOME, EXPENSE, TRANSFER }
enum class PaymentMethod(val labelEn: String, val labelHi: String) {
    UPI("UPI", "UPI"),
    CASH("Cash", "नकद"),
    BANK_TRANSFER("Bank Transfer", "बैंक ट्रांसफर"),
    DEBIT_CARD("Debit Card", "डेबिट कार्ड"),
    CREDIT_CARD("Credit Card", "क्रेडिट कार्ड"),
    CHEQUE("Cheque", "चेक"),
}
enum class LoanDirection { BORROWED, LENT }
enum class LoanStatus { ACTIVE, PAID_OFF }
enum class BillFrequency(val labelEn: String, val labelHi: String) {
    WEEKLY("Weekly", "साप्ताहिक"),
    MONTHLY("Monthly", "मासिक"),
    QUARTERLY("Quarterly", "तिमाही"),
    YEARLY("Yearly", "वार्षिक"),
}
enum class BillType { BILL, INCOME, EMI, SUBSCRIPTION }
enum class GoalCategory(val labelEn: String, val labelHi: String, val iconName: String) {
    CAR("New Car", "नई कार", "DirectionsCar"),
    HOUSE("New House", "नया घर", "Home"),
    EDUCATION("Child Education", "बच्चों की शिक्षा", "School"),
    EMERGENCY("Emergency Fund", "आपातकालीन निधि", "Shield"),
    MARRIAGE("Marriage Fund", "विवाह निधि", "Favorite"),
    VACATION("Vacation", "छुट्टी / यात्रा", "BeachAccess"),
    GENERAL("General Savings", "सामान्य बचत", "Savings"),
}

inline fun <reified T : Enum<T>> safeEnum(raw: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val language: String = "en",
    val themeMode: String = "SYSTEM",
    val overallMonthlyBudget: Double = 50000.0,
    val currency: String = "INR",
    val sampleDataSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Account(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = "BANK",
    val openingBalance: Double = 0.0,
    val bankName: String = "",
    val accountLast4: String = "",
    val colorHex: String = "#1E40AF",
    val iconName: String = "AccountBalance",
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val relationship: String = "",
    val role: String = "MEMBER",
    val monthlyIncome: Double = 0.0,
    val avatarColorHex: String = "#0A1E3D",
    val photoUri: String = "",
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nameEn: String = "",
    val nameHi: String = "",
    val type: String = "EXPENSE",
    val iconName: String = "Category",
    val colorHex: String = "#1E40AF",
    val monthlyBudget: Double = 0.0,
    val subcategories: List<String> = emptyList(),
    val favorite: Boolean = false,
    val defaultCategory: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayName(isHindi: Boolean): String = if (isHindi && nameHi.isNotBlank()) nameHi else nameEn
}

@Keep
@IgnoreExtraProperties
data class Transaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "EXPENSE",
    val categoryId: String = "",
    val categoryName: String = "",
    val subcategory: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val toAccountId: String = "",
    val toAccountName: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val paymentMethod: String = "UPI",
    val txDateMillis: Long = 0L,
    val partyName: String = "",
    val description: String = "",
    val notes: String = "",
    val receiptUri: String = "",
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partyName: String = "",
    val direction: String = "BORROWED",
    val principalAmount: Double = 0.0,
    val interestRate: Double = 0.0,
    val paidAmount: Double = 0.0,
    val emiAmount: Double = 0.0,
    val loanDateMillis: Long = 0L,
    val dueDateMillis: Long = 0L,
    val status: String = "ACTIVE",
    val notes: String = "",
    val paymentHistory: List<String> = emptyList(),
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val remainingAmount: Double get() = (principalAmount - paidAmount).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class RecurringBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val categoryName: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val frequency: String = "MONTHLY",
    val dueDayOfMonth: Int = 1,
    val nextDueMillis: Long = 0L,
    val billType: String = "BILL",
    val paidCurrentCycle: Boolean = false,
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val targetDateMillis: Long = 0L,
    val category: String = "GENERAL",
    val notes: String = "",
    val sampleRecord: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val remainingAmount: Double get() = (targetAmount - savedAmount).coerceAtLeast(0.0)
    val progress: Float get() = if (targetAmount > 0) (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f) else 0f
}

/**
 * All 7 default income categories + 25 default expense categories specified in GharKhata brief.
 */
object DefaultCategories {
    data class Seed(
        val id: String,
        val nameEn: String,
        val nameHi: String,
        val type: CategoryType,
        val icon: String,
        val color: String,
        val budget: Double = 0.0,
        val favorite: Boolean = false,
        val subs: List<String> = emptyList(),
    )

    val all: List<Seed> = listOf(
        // Income (7)
        Seed("inc_salary", "Salary", "वेतन", CategoryType.INCOME, "Work", "#10B981", favorite = true),
        Seed("inc_business", "Business Income", "व्यापार आय", CategoryType.INCOME, "Storefront", "#047857", favorite = true),
        Seed("inc_freelance", "Freelancing", "फ्रीलांसिंग", CategoryType.INCOME, "Laptop", "#0891B2"),
        Seed("inc_rental", "Rental Income", "किराया आय", CategoryType.INCOME, "Apartment", "#1E40AF"),
        Seed("inc_agri", "Agriculture Income", "कृषि आय", CategoryType.INCOME, "Agriculture", "#16A34A"),
        Seed("inc_interest", "Interest Income", "ब्याज आय", CategoryType.INCOME, "TrendingUp", "#0A1E3D"),
        Seed("inc_other", "Other Income", "अन्य आय", CategoryType.INCOME, "Savings", "#0D9488"),

        // Expense (25)
        Seed("exp_grocery", "Grocery & Ration", "किराना और राशन", CategoryType.EXPENSE, "ShoppingCart", "#1E40AF", 12000.0, true, listOf("Atta & Rice", "Pulses", "Cooking Oil", "Spices")),
        Seed("exp_veg", "Vegetables & Fruits", "सब्जी और फल", CategoryType.EXPENSE, "Eco", "#16A34A", 4500.0, true, listOf("Daily Veg", "Fruits")),
        Seed("exp_milk", "Milk & Dairy", "दूध और डेयरी", CategoryType.EXPENSE, "LocalDrink", "#0891B2", 3000.0, true, listOf("Milk", "Curd", "Paneer", "Ghee")),
        Seed("exp_electricity", "Electricity Bill", "बिजली बिल", CategoryType.EXPENSE, "Bolt", "#D97706", 3500.0, true),
        Seed("exp_water", "Water Bill", "पानी बिल", CategoryType.EXPENSE, "WaterDrop", "#0284C7", 800.0),
        Seed("exp_gas", "Gas Cylinder", "गैस सिलेंडर", CategoryType.EXPENSE, "LocalFireDepartment", "#EA580C", 1200.0),
        Seed("exp_mobile", "Mobile Recharge", "मोबाइल रिचार्ज", CategoryType.EXPENSE, "PhoneAndroid", "#4F46E5", 1000.0),
        Seed("exp_internet", "Internet Bill", "इंटरनेट बिल", CategoryType.EXPENSE, "Wifi", "#2563EB", 1000.0),
        Seed("exp_rent", "House Rent", "मकान किराया", CategoryType.EXPENSE, "Home", "#0A1E3D", 15000.0, true),
        Seed("exp_edu", "Education & School Fees", "शिक्षा और स्कूल फीस", CategoryType.EXPENSE, "School", "#7C3AED", 8000.0),
        Seed("exp_medical", "Medical & Medicines", "दवाई और मेडिकल", CategoryType.EXPENSE, "Medication", "#DC2626", 3000.0, true),
        Seed("exp_hospital", "Hospital Expenses", "अस्पताल खर्च", CategoryType.EXPENSE, "LocalHospital", "#B91C1C", 0.0),
        Seed("exp_transport", "Transportation", "परिवहन", CategoryType.EXPENSE, "DirectionsBus", "#0E7490", 2000.0),
        Seed("exp_fuel", "Petrol & Diesel", "पेट्रोल और डीजल", CategoryType.EXPENSE, "LocalGasStation", "#B45309", 4000.0, true),
        Seed("exp_shopping", "Shopping", "खरीदारी", CategoryType.EXPENSE, "ShoppingBag", "#DB2777", 5000.0),
        Seed("exp_clothing", "Clothing", "कपड़े", CategoryType.EXPENSE, "Checkroom", "#BE185D", 3000.0),
        Seed("exp_ent", "Entertainment", "मनोरंजन", CategoryType.EXPENSE, "Movie", "#9333EA", 1500.0),
        Seed("exp_food", "Restaurant & Food", "रेस्टोरेंट और भोजन", CategoryType.EXPENSE, "Restaurant", "#F59E0B", 3500.0, true),
        Seed("exp_travel", "Travel & Tourism", "यात्रा और पर्यटन", CategoryType.EXPENSE, "Flight", "#0369A1", 0.0),
        Seed("exp_maint", "Home Maintenance", "घर रखरखाव", CategoryType.EXPENSE, "Build", "#475569", 2000.0),
        Seed("exp_emi", "EMI & Loan Payment", "EMI और ऋण भुगतान", CategoryType.EXPENSE, "CreditCard", "#991B1B", 0.0),
        Seed("exp_insurance", "Insurance", "बीमा", CategoryType.EXPENSE, "Security", "#0F766E", 0.0),
        Seed("exp_religious", "Religious & Social Expenses", "धार्मिक और सामाजिक खर्च", CategoryType.EXPENSE, "TempleHindu", "#C2410C", 1500.0),
        Seed("exp_events", "Family Events", "पारिवारिक कार्यक्रम", CategoryType.EXPENSE, "Celebration", "#A21CAF", 0.0),
        Seed("exp_other", "Other Expenses", "अन्य खर्च", CategoryType.EXPENSE, "Category", "#64748B", 2000.0),
    )
}
