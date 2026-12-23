package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.financialColors

@Composable
fun BillsScreen(
    bills: List<RecurringBill>,
    accounts: List<Account>,
    onSaveBill: (RecurringBill, String?) -> Unit,
    onMarkPaid: (RecurringBill) -> Unit,
    onDeleteBill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    var showAdd by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.navBills, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_bill_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.addBill)
                }
            }
        }

        if (bills.isEmpty()) {
            item {
                EmptyLedgerCard(
                    title = "No recurring bills yet",
                    hint = "Add monthly salary, house rent, electricity, school fees, EMI, or subscriptions.",
                    actionLabel = s.addBill,
                    onAction = { showAdd = true },
                )
            }
        } else {
            items(bills, key = { it.id }) { bill ->
                val isOverdue = !bill.paidCurrentCycle && bill.nextDueMillis < System.currentTimeMillis()
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${bill.billType} • ${bill.frequency} • Due ${Formatters.dateMedium(bill.nextDueMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            when {
                                bill.paidCurrentCycle -> StatusPill(s.paid, fin.income, fin.incomeContainer)
                                isOverdue -> StatusPill(s.overdue, fin.expense, fin.expenseContainer)
                                else -> StatusPill(s.upcoming, fin.warning, fin.warningContainer)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                Formatters.inr(bill.amount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (bill.billType == BillType.INCOME.name) fin.income else fin.expense,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!bill.paidCurrentCycle) {
                                    FilledTonalButton(onClick = { onMarkPaid(bill) }) {
                                        Text(s.markPaid)
                                    }
                                }
                                IconButton(onClick = { onDeleteBill(bill.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var billType by remember { mutableStateOf(BillType.BILL.name) }
        var freq by remember { mutableStateOf(BillFrequency.MONTHLY.name) }
        var dueDay by remember { mutableStateOf("5") }
        var reminder by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.addBill) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(s.title) }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(s.amount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BillType.entries) { bt ->
                            FilterChip(selected = billType == bt.name, onClick = { billType = bt.name }, label = { Text(bt.name) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BillFrequency.entries) { f ->
                            FilterChip(selected = freq == f.name, onClick = { freq = f.name }, label = { Text(if (s.isHindi) f.labelHi else f.labelEn) })
                        }
                    }
                    OutlinedTextField(value = dueDay, onValueChange = { dueDay = it }, label = { Text("Due Day (1-31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Reminder Alert", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = reminder, onCheckedChange = { enabled ->
                            reminder = enabled
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amt > 0) {
                        val acc = accounts.firstOrNull()
                        val cal = java.util.Calendar.getInstance()
                        val day = (dueDay.toIntOrNull() ?: 1).coerceIn(1, 28)
                        cal.set(java.util.Calendar.DAY_OF_MONTH, day)
                        if (cal.timeInMillis < System.currentTimeMillis()) cal.add(java.util.Calendar.MONTH, 1)
                        onSaveBill(
                            RecurringBill(
                                title = title.trim(),
                                amount = amt,
                                categoryName = if (billType == BillType.INCOME.name) "Salary" else title.trim(),
                                accountId = acc?.id ?: "acc_cash_wallet",
                                accountName = acc?.name ?: "Cash Wallet",
                                frequency = freq,
                                dueDayOfMonth = day,
                                nextDueMillis = cal.timeInMillis,
                                billType = billType,
                                reminderEnabled = reminder,
                            ),
                            null,
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } },
        )
    }
}

@Composable
fun GoalsScreen(
    goals: List<SavingsGoal>,
    summary: DashboardSummary,
    onSaveGoal: (SavingsGoal, String?) -> Unit,
    onAddFunds: (SavingsGoal, Double) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    var showAdd by remember { mutableStateOf(false) }
    var fundingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Net Worth Calculator Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(Brush.linearGradient(listOf(fin.heroStart, fin.heroEnd)))
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.netWorth, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    Text(Formatters.inr(summary.netWorth), style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "${Formatters.compactInr(summary.availableBalance)} Assets + ${Formatters.compactInr(summary.lentRemaining)} Lent − ${Formatters.compactInr(summary.borrowedRemaining)} Debt",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.navGoals, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_goal_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.addGoal)
                }
            }
        }

        if (goals.isEmpty()) {
            item {
                EmptyLedgerCard(
                    title = "No savings goals yet",
                    hint = "Set goals for an Emergency Fund, New House, Car, Child Education, or Vacation.",
                    actionLabel = s.addGoal,
                    onAction = { showAdd = true },
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val cat = safeEnum(goal.category, GoalCategory.GENERAL)
                val pct = (goal.progress * 100).toInt()
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(fin.incomeContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Formatters.iconFor(cat.iconName), contentDescription = cat.labelEn, tint = fin.income, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(if (s.isHindi) cat.labelHi else cat.labelEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("$pct%", fin.income, fin.incomeContainer)
                        }
                        BudgetProgressBar(goal.progress)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.savedAmount}: ${Formatters.inr(goal.savedAmount)}", style = MaterialTheme.typography.labelSmall, color = fin.income, fontWeight = FontWeight.SemiBold)
                            Text("${s.remaining}: ${Formatters.inr(goal.remainingAmount)}", style = MaterialTheme.typography.labelSmall)
                            Text("${s.targetAmount}: ${Formatters.compactInr(goal.targetAmount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { fundingGoal = goal }) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.addFunds)
                            }
                            IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var saved by remember { mutableStateOf("0") }
        var cat by remember { mutableStateOf(GoalCategory.EMERGENCY) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.addGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(s.title) }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text(s.targetAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = saved, onValueChange = { saved = it }, label = { Text(s.savedAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GoalCategory.entries) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(if (s.isHindi) c.labelHi else c.labelEn) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val t = target.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && t > 0) {
                        onSaveGoal(
                            SavingsGoal(
                                title = title.trim(),
                                targetAmount = t,
                                savedAmount = saved.toDoubleOrNull() ?: 0.0,
                                targetDateMillis = System.currentTimeMillis() + 86_400_000L * 365,
                                category = cat.name,
                            ),
                            null,
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } },
        )
    }

    fundingGoal?.let { g ->
        var amtText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { fundingGoal = null },
            title = { Text("${s.addFunds} — ${g.title}") },
            text = {
                OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(s.amount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    amtText.toDoubleOrNull()?.takeIf { it > 0 }?.let { onAddFunds(g, it) }
                    fundingGoal = null
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { fundingGoal = null }) { Text(s.cancel) } },
        )
    }
}
