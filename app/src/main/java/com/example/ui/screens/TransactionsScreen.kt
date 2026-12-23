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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.*
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.TransactionRow
import com.example.ui.theme.financialColors
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    transactions: List<Transaction>,
    accounts: List<Account>,
    members: List<FamilyMember>,
    categories: List<Category>,
    initialMemberFilter: String?,
    onClearMemberFilter: () -> Unit,
    onEdit: (Transaction) -> Unit,
    onDuplicate: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var dateRange by remember { mutableStateOf("ALL") }
    var memberFilter by remember(initialMemberFilter) { mutableStateOf(initialMemberFilter) }
    var accountFilter by remember { mutableStateOf<String?>(null) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var paymentFilter by remember { mutableStateOf<String?>(null) }
    var showAdvancedFilters by remember { mutableStateOf(false) }

    val filtered = remember(transactions, searchQuery, typeFilter, dateRange, memberFilter, accountFilter, categoryFilter, paymentFilter) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val startBound = when (dateRange) {
            "TODAY" -> cal.apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            "7D" -> now - 7 * 86_400_000L
            "MONTH" -> cal.apply {
                set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            "YEAR" -> cal.apply {
                set(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            }.timeInMillis
            else -> 0L
        }
        val q = searchQuery.trim().lowercase()
        transactions.filter { tx ->
            val matchType = typeFilter == "ALL" || tx.type == typeFilter
            val matchDate = tx.txDateMillis >= startBound
            val matchMember = memberFilter == null || tx.memberId == memberFilter
            val matchAccount = accountFilter == null || tx.accountId == accountFilter || tx.toAccountId == accountFilter
            val matchCategory = categoryFilter == null || tx.categoryName == categoryFilter
            val matchPay = paymentFilter == null || tx.paymentMethod == paymentFilter
            val matchQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.categoryName.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.partyName.lowercase().contains(q) ||
                tx.memberName.lowercase().contains(q) ||
                tx.amount.toString().contains(q)
            matchType && matchDate && matchMember && matchAccount && matchCategory && matchPay && matchQuery
        }
    }

    val sumIncome = remember(filtered) { filtered.filter { it.type == "INCOME" }.sumOf { it.amount } }
    val sumExpense = remember(filtered) { filtered.filter { it.type == "EXPENSE" }.sumOf { it.amount } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Search Bar & Filter Toggle
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(s.searchHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).testTag("ledger_search_input"),
            )
            FilledTonalIconButton(
                onClick = { showAdvancedFilters = !showAdvancedFilters },
                modifier = Modifier.testTag("ledger_filter_toggle"),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Advanced filters")
            }
        }

        // Type & Date Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val typeChips = listOf("ALL" to s.filterAll, "INCOME" to s.income, "EXPENSE" to s.expense, "TRANSFER" to s.transferLabel)
            items(typeChips) { (code, label) ->
                FilterChip(
                    selected = typeFilter == code,
                    onClick = { typeFilter = code },
                    label = { Text(label) },
                )
            }
            val dates = listOf("TODAY" to (if (s.isHindi) "आज" else "Today"), "7D" to "7D", "MONTH" to (if (s.isHindi) "माह" else "Month"), "YEAR" to (if (s.isHindi) "वर्ष" else "Year"))
            items(dates) { (code, label) ->
                FilterChip(
                    selected = dateRange == code,
                    onClick = { dateRange = if (dateRange == code) "ALL" else code },
                    label = { Text(label) },
                )
            }
        }

        // Active member chip
        if (memberFilter != null) {
            val mName = members.firstOrNull { it.id == memberFilter }?.name ?: "Member"
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                InputChip(
                    selected = true,
                    onClick = {
                        memberFilter = null
                        onClearMemberFilter()
                    },
                    label = { Text("${s.familyMember}: $mName") },
                    trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear member filter", Modifier.size(16.dp)) },
                )
            }
        }

        // Advanced Filter Drawer
        if (showAdvancedFilters) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterDropdownRow(
                        label = s.familyMember,
                        selectedLabel = members.firstOrNull { it.id == memberFilter }?.name ?: s.filterAll,
                        options = listOf(null to s.filterAll) + members.map { it.id to it.name },
                        onSelect = { memberFilter = it },
                    )
                    FilterDropdownRow(
                        label = s.account,
                        selectedLabel = accounts.firstOrNull { it.id == accountFilter }?.name ?: s.filterAll,
                        options = listOf(null to s.filterAll) + accounts.map { it.id to it.name },
                        onSelect = { accountFilter = it },
                    )
                    FilterDropdownRow(
                        label = s.category,
                        selectedLabel = categoryFilter ?: s.filterAll,
                        options = listOf(null to s.filterAll) + categories.map { it.nameEn to it.displayName(s.isHindi) },
                        onSelect = { categoryFilter = it },
                    )
                    FilterDropdownRow(
                        label = s.paymentMethod,
                        selectedLabel = paymentFilter ?: s.filterAll,
                        options = listOf(null to s.filterAll) + PaymentMethod.entries.map { it.name to if (s.isHindi) it.labelHi else it.labelEn },
                        onSelect = { paymentFilter = it },
                    )
                    TextButton(
                        onClick = {
                            typeFilter = "ALL"; dateRange = "ALL"; memberFilter = null
                            accountFilter = null; categoryFilter = null; paymentFilter = null; searchQuery = ""
                            onClearMemberFilter()
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(if (s.isHindi) "सभी फ़िल्टर हटाएं" else "Reset All Filters")
                    }
                }
            }
        }

        // Totals strip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.small, color = fin.incomeContainer, modifier = Modifier.weight(1f)) {
                Text(
                    "+${Formatters.compactInr(sumIncome)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fin.income,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Surface(shape = MaterialTheme.shapes.small, color = fin.expenseContainer, modifier = Modifier.weight(1f)) {
                Text(
                    "-${Formatters.compactInr(sumExpense)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fin.expense,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) {
                Text(
                    "${filtered.size} ${if (s.isHindi) "एंट्री" else "items"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        actionLabel = s.addExpense,
                        onAction = onAddClick,
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRow(
                        tx = tx,
                        onClick = { onEdit(tx) },
                        onDuplicate = { onDuplicate(tx) },
                        onDelete = { onDelete(tx) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterDropdownRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(selectedLabel, style = MaterialTheme.typography.labelMedium)
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            onSelect(value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
