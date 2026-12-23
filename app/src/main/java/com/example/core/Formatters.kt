package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.DecimalFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun inr(amount: Double, showDecimals: Boolean = false): String {
        val formatter = NumberFormat.getCurrencyInstance(indianLocale) as DecimalFormat
        val symbols = formatter.decimalFormatSymbols
        symbols.currencySymbol = "₹"
        formatter.decimalFormatSymbols = symbols
        formatter.maximumFractionDigits = if (showDecimals) 2 else 0
        formatter.minimumFractionDigits = if (showDecimals) 2 else 0
        return if (amount < 0) "-${formatter.format(abs(amount))}" else formatter.format(amount)
    }

    fun compactInr(amount: Double): String {
        val a = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            a >= 10_000_000 -> "${sign}₹${String.format(Locale.US, "%.1f", a / 10_000_000)}Cr"
            a >= 100_000 -> "${sign}₹${String.format(Locale.US, "%.1f", a / 100_000)}L"
            a >= 1_000 -> "${sign}₹${String.format(Locale.US, "%.1f", a / 1_000)}K"
            else -> "${sign}₹${a.toInt()}"
        }
    }

    fun dateShort(millis: Long): String =
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))

    fun dateMedium(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

    fun monthYear(millis: Long): String =
        SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(millis))

    fun dateTime(millis: Long): String =
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))

    fun parseColor(hex: String, fallback: Color = Color(0xFF1E40AF)): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }

    fun iconFor(name: String): ImageVector = when (name) {
        "ShoppingCart" -> Icons.Rounded.ShoppingCart
        "Eco" -> Icons.Rounded.Eco
        "LocalDrink" -> Icons.Rounded.LocalDrink
        "Bolt" -> Icons.Rounded.Bolt
        "WaterDrop" -> Icons.Rounded.WaterDrop
        "LocalFireDepartment" -> Icons.Rounded.LocalFireDepartment
        "PhoneAndroid" -> Icons.Rounded.PhoneAndroid
        "Wifi" -> Icons.Rounded.Wifi
        "Home" -> Icons.Rounded.Home
        "School" -> Icons.Rounded.School
        "Medication" -> Icons.Rounded.Medication
        "LocalHospital" -> Icons.Rounded.LocalHospital
        "DirectionsBus" -> Icons.Rounded.DirectionsBus
        "LocalGasStation" -> Icons.Rounded.LocalGasStation
        "ShoppingBag" -> Icons.Rounded.ShoppingBag
        "Checkroom" -> Icons.Rounded.Checkroom
        "Movie" -> Icons.Rounded.Movie
        "Restaurant" -> Icons.Rounded.Restaurant
        "Flight" -> Icons.Rounded.Flight
        "Build" -> Icons.Rounded.Build
        "CreditCard" -> Icons.Rounded.CreditCard
        "Security" -> Icons.Rounded.Security
        "TempleHindu" -> Icons.Rounded.TempleHindu
        "Celebration" -> Icons.Rounded.Celebration
        "AccountBalance" -> Icons.Rounded.AccountBalance
        "AccountBalanceWallet" -> Icons.Rounded.AccountBalanceWallet
        "QrCode2" -> Icons.Rounded.QrCode2
        "Work" -> Icons.Rounded.Work
        "Storefront" -> Icons.Rounded.Storefront
        "Laptop" -> Icons.Rounded.Laptop
        "Apartment" -> Icons.Rounded.Apartment
        "Agriculture" -> Icons.Rounded.Agriculture
        "TrendingUp" -> Icons.Rounded.TrendingUp
        "Savings" -> Icons.Rounded.Savings
        "DirectionsCar" -> Icons.Rounded.DirectionsCar
        "Shield" -> Icons.Rounded.Shield
        "Favorite" -> Icons.Rounded.Favorite
        "BeachAccess" -> Icons.Rounded.BeachAccess
        else -> Icons.Rounded.Category
    }

    /**
     * Parses spoken bilingual text like "Grocery 500", "सब्जी 250 रुपये", or "Salary 55000"
     */
    data class VoiceParseResult(val title: String, val amount: Double?, val isIncome: Boolean)

    fun parseVoiceEntry(spoken: String): VoiceParseResult {
        val cleaned = spoken.trim().replace(",", "")
        val numberRegex = Regex("""(\d+(?:\.\d{1,2})?)""")
        val amountMatch = numberRegex.find(cleaned)
        val amount = amountMatch?.value?.toDoubleOrNull()
        val lower = cleaned.lowercase(Locale.getDefault())
        val isIncome = listOf(
            "salary", "income", "received", "earning", "rent received", "interest",
            "वेतन", "आय", "मिली", "मिले", "कमाई", "सैलरी", "ब्याज"
        ).any { lower.contains(it) }
        val titleClean = cleaned
            .replace(numberRegex, "")
            .replace(Regex("""\b(rupees|rs|inr|rupaye|रुपये|रुपए|का|की|के|spent|paid|for|add|expense|income)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        return VoiceParseResult(
            title = titleClean.ifBlank { if (isIncome) "Voice Income" else "Voice Expense" },
            amount = amount,
            isIncome = isIncome,
        )
    }
}
