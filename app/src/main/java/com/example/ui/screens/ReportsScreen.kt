package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Transaction
import com.example.data.TransactionType
import com.example.ui.CategorySlice
import com.example.ui.DashboardSummary
import com.example.ui.components.BudgetProgressBar
import com.example.ui.components.CategoryDonutChart
import com.example.ui.theme.financialColors
import java.util.Calendar

@Composable
fun ReportsScreen(
    transactions: List<Transaction>,
    summary: DashboardSummary,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    val context = LocalContext.current

    var period by remember { mutableStateOf("MONTHLY") }
    var breakdownTab by remember { mutableStateOf("CATEGORY") }

    val periodFiltered = remember(transactions, period) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val start = when (period) {
            "DAILY" -> cal.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
            "WEEKLY" -> now - 7 * 86_400_000L
            "MONTHLY" -> cal.apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
            "QUARTERLY" -> now - 90 * 86_400_000L
            else -> cal.apply { set(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
        }
        transactions.filter { it.txDateMillis >= start }
    }

    val pIncome = remember(periodFiltered) { periodFiltered.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount } }
    val pExpense = remember(periodFiltered) { periodFiltered.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount } }
    val pSavings = pIncome - pExpense

    val breakdownRows = remember(periodFiltered, breakdownTab) {
        val expenseOnly = periodFiltered.filter { it.type == TransactionType.EXPENSE.name }
        val grouped = when (breakdownTab) {
            "MEMBER" -> expenseOnly.groupBy { it.memberName.ifBlank { "Family" } }
            "ACCOUNT" -> expenseOnly.groupBy { it.accountName.ifBlank { "Account" } }
            else -> expenseOnly.groupBy { it.categoryName.ifBlank { "Other" } }
        }
        grouped.entries.map { (k, list) -> k to list.sumOf { it.amount } }.sortedByDescending { it.second }
    }
    val maxRow = (breakdownRows.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Period selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val periods = listOf("DAILY" to s.daily, "WEEKLY" to s.weekly, "MONTHLY" to s.monthly, "QUARTERLY" to s.quarterly, "YEARLY" to s.yearly)
                items(periods) { (code, label) ->
                    FilterChip(selected = period == code, onClick = { period = code }, label = { Text(label) })
                }
            }
        }

        // Export Buttons (Real PDF, CSV, Excel UTF-8!)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { ExportHelper.exportPdfReport(context, period, pIncome, pExpense, pSavings, summary.netWorth, periodFiltered) },
                    modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
                FilledTonalButton(
                    onClick = { ExportHelper.exportCsv(context, periodFiltered, forExcel = false) },
                    modifier = Modifier.weight(1f).testTag("export_csv_button"),
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV")
                }
                FilledTonalButton(
                    onClick = { ExportHelper.exportCsv(context, periodFiltered, forExcel = true) },
                    modifier = Modifier.weight(1f).testTag("export_excel_button"),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel")
                }
            }
        }

        // Summary KPI strip
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(s.income, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.compactInr(pIncome), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fin.income)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.expense, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.compactInr(pExpense), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fin.expense)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(s.totalSavings, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.compactInr(pSavings), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (pSavings >= 0) fin.income else fin.expense)
                    }
                }
            }
        }

        // Donut Visualization
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.categoryBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val slices = breakdownRows.mapIndexed { idx, (k, v) ->
                        CategorySlice(k, v, listOf("#1E40AF", "#10B981", "#F59E0B", "#DC2626", "#0891B2", "#7C3AED")[idx % 6], 0.0)
                    }
                    CategoryDonutChart(slices = slices, centerLabel = period)
                }
            }
        }

        // Breakdown Tabs
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = breakdownTab == "CATEGORY", onClick = { breakdownTab = "CATEGORY" }, label = { Text(s.byCategory) })
                FilterChip(selected = breakdownTab == "MEMBER", onClick = { breakdownTab = "MEMBER" }, label = { Text(s.byMember) })
                FilterChip(selected = breakdownTab == "ACCOUNT", onClick = { breakdownTab = "ACCOUNT" }, label = { Text(s.byAccount) })
            }
        }

        items(breakdownRows) { (name, amt) ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(Formatters.inr(amt), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    BudgetProgressBar((amt / maxRow).toFloat().coerceIn(0f, 1f))
                }
            }
        }
    }
}
