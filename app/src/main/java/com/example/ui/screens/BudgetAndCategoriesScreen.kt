package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.*
import com.example.ui.DashboardSummary
import com.example.ui.components.BudgetProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.financialColors

@Composable
fun BudgetAndCategoriesScreen(
    summary: DashboardSummary,
    categories: List<Category>,
    transactions: List<Transaction>,
    onUpdateOverallBudget: (Double) -> Unit,
    onSaveCategory: (Category, String?) -> Unit,
    onDeleteCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors

    var showBudgetDialog by remember { mutableStateOf(false) }
    var showCatDialog by remember { mutableStateOf(false) }
    var editingCat by remember { mutableStateOf<Category?>(null) }
    var catTypeTab by remember { mutableStateOf(CategoryType.EXPENSE.name) }

    val spentByCategory = remember(transactions) {
        val cal = java.util.Calendar.getInstance()
        val m = cal.get(java.util.Calendar.MONTH)
        val y = cal.get(java.util.Calendar.YEAR)
        val map = mutableMapOf<String, Double>()
        transactions.filter { it.type == TransactionType.EXPENSE.name }.forEach { tx ->
            cal.timeInMillis = tx.txDateMillis
            if (cal.get(java.util.Calendar.MONTH) == m && cal.get(java.util.Calendar.YEAR) == y) {
                map[tx.categoryName] = (map[tx.categoryName] ?: 0.0) + tx.amount
            }
        }
        map
    }

    val displayedCats = remember(categories, catTypeTab) {
        categories.filter { it.type == catTypeTab }.sortedWith(compareByDescending<Category> { it.favorite }.thenByDescending { it.monthlyBudget })
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Overall Monthly & Yearly Budget Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(s.overallBudget, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${s.yearlyBudget}: ${Formatters.inr(summary.monthlyBudget * 12)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { showBudgetDialog = true }, modifier = Modifier.testTag("edit_overall_budget_button")) {
                            Icon(Icons.Rounded.Edit, contentDescription = s.edit)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${Formatters.inr(summary.monthExpense)} / ${Formatters.inr(summary.monthlyBudget)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    BudgetProgressBar(summary.budgetUsedPercent)
                    Spacer(Modifier.height(8.dp))
                    val pct = (summary.budgetUsedPercent * 100).toInt()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${s.remainingBudget}: ${Formatters.inr(summary.remainingBudget)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (summary.remainingBudget >= 0) fin.income else fin.expense,
                            fontWeight = FontWeight.SemiBold,
                        )
                        when {
                            summary.budgetUsedPercent >= 1f -> StatusPill(s.budgetAlert100, fin.expense, fin.expenseContainer)
                            summary.budgetUsedPercent >= 0.9f -> StatusPill(s.budgetAlert90, Color(0xFFEA580C), Color(0xFFFFEDD5))
                            summary.budgetUsedPercent >= 0.75f -> StatusPill(s.budgetAlert75, fin.warning, fin.warningContainer)
                            else -> StatusPill("$pct%", fin.income, fin.incomeContainer)
                        }
                    }
                }
            }
        }

        // Category Management Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = catTypeTab == "EXPENSE", onClick = { catTypeTab = "EXPENSE" }, label = { Text(s.expense) })
                    FilterChip(selected = catTypeTab == "INCOME", onClick = { catTypeTab = "INCOME" }, label = { Text(s.income) })
                }
                FilledTonalButton(
                    onClick = { editingCat = null; showCatDialog = true },
                    modifier = Modifier.testTag("add_category_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.addCategory)
                }
            }
        }

        items(displayedCats, key = { it.id }) { cat ->
            val spent = spentByCategory[cat.nameEn] ?: 0.0
            val ratio = if (cat.monthlyBudget > 0) (spent / cat.monthlyBudget).toFloat() else 0f
            val accent = Formatters.parseColor(cat.colorHex)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Formatters.iconFor(cat.iconName), contentDescription = cat.nameEn, tint = accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.displayName(s.isHindi), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (cat.subcategories.isNotEmpty()) {
                                Text(
                                    cat.subcategories.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        IconButton(onClick = { onSaveCategory(cat.copy(favorite = !cat.favorite), cat.id) }) {
                            Icon(
                                if (cat.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (cat.favorite) fin.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { editingCat = cat; showCatDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                        }
                        if (!cat.defaultCategory) {
                            IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                            }
                        }
                    }

                    if (cat.type == "EXPENSE" && cat.monthlyBudget > 0) {
                        BudgetProgressBar(ratio)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${Formatters.inr(spent)} / ${Formatters.inr(cat.monthlyBudget)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            when {
                                ratio >= 1f -> StatusPill(s.budgetAlert100, fin.expense, fin.expenseContainer)
                                ratio >= 0.9f -> StatusPill(s.budgetAlert90, Color(0xFFEA580C), Color(0xFFFFEDD5))
                                ratio >= 0.75f -> StatusPill(s.budgetAlert75, fin.warning, fin.warningContainer)
                                else -> Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = fin.income, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        var bText by remember { mutableStateOf(summary.monthlyBudget.toString().removeSuffix(".0")) }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text(s.overallBudget) },
            text = {
                OutlinedTextField(
                    value = bText,
                    onValueChange = { bText = it },
                    label = { Text(s.amount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    bText.toDoubleOrNull()?.let { onUpdateOverallBudget(it) }
                    showBudgetDialog = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text(s.cancel) } },
        )
    }

    if (showCatDialog) {
        CategoryEditorDialog(
            editing = editingCat,
            defaultType = catTypeTab,
            onDismiss = { showCatDialog = false },
            onSave = { cat -> onSaveCategory(cat, editingCat?.id); showCatDialog = false },
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    editing: Category?,
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
) {
    val s = LocalAppStrings.current
    var nameEn by remember { mutableStateOf(editing?.nameEn ?: "") }
    var nameHi by remember { mutableStateOf(editing?.nameHi ?: "") }
    var type by remember { mutableStateOf(editing?.type ?: defaultType) }
    var budgetText by remember { mutableStateOf(editing?.monthlyBudget?.toString()?.removeSuffix(".0") ?: "0") }
    var subsText by remember { mutableStateOf(editing?.subcategories?.joinToString(", ") ?: "") }
    var iconName by remember { mutableStateOf(editing?.iconName ?: "Category") }
    var colorHex by remember { mutableStateOf(editing?.colorHex ?: "#1E40AF") }

    val iconOptions = listOf("Category", "ShoppingCart", "Home", "DirectionsCar", "Agriculture", "Celebration", "Build", "School", "Medication", "Flight")
    val colorOptions = listOf("#1E40AF", "#10B981", "#0A1E3D", "#D97706", "#DC2626", "#7C3AED", "#EA580C", "#0891B2")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) s.addCategory else "${s.edit} ${editing.nameEn}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Category Name (English)") }, singleLine = true)
                OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("श्रेणी नाम (Hindi)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE" }, label = { Text(s.expense) })
                    FilterChip(selected = type == "INCOME", onClick = { type = "INCOME" }, label = { Text(s.income) })
                }
                if (type == "EXPENSE") {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text(s.monthlyBudget) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = subsText,
                    onValueChange = { subsText = it },
                    label = { Text("Subcategories (comma separated)") },
                    singleLine = true,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(iconOptions) { ic ->
                        FilterChip(
                            selected = iconName == ic,
                            onClick = { iconName = ic },
                            label = { Icon(Formatters.iconFor(ic), contentDescription = ic, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(colorOptions) { hex ->
                        val col = Formatters.parseColor(hex)
                        Surface(
                            onClick = { colorHex = hex },
                            shape = RoundedCornerShape(99.dp),
                            color = col,
                            modifier = Modifier.size(30.dp),
                            border = if (colorHex == hex) androidx.compose.foundation.BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (nameEn.isNotBlank()) {
                    val subs = subsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(30)
                    onSave(
                        Category(
                            nameEn = nameEn.trim(),
                            nameHi = nameHi.trim().ifBlank { nameEn.trim() },
                            type = type,
                            iconName = iconName,
                            colorHex = colorHex,
                            monthlyBudget = if (type == "EXPENSE") (budgetText.toDoubleOrNull() ?: 0.0) else 0.0,
                            subcategories = subs,
                            favorite = editing?.favorite ?: false,
                            defaultCategory = editing?.defaultCategory ?: false,
                        )
                    )
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
