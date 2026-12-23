package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Loan
import com.example.data.LoanDirection
import com.example.data.LoanStatus
import com.example.ui.components.BudgetProgressBar
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.financialColors

@Composable
fun LoansScreen(
    loans: List<Loan>,
    onSaveLoan: (Loan, String?) -> Unit,
    onRecordPayment: (Loan, Double, String) -> Unit,
    onDeleteLoan: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    var tabDirection by remember { mutableStateOf(LoanDirection.BORROWED.name) }
    var showAddDialog by remember { mutableStateOf(false) }
    var payingLoan by remember { mutableStateOf<Loan?>(null) }

    val filtered = remember(loans, tabDirection) { loans.filter { it.direction == tabDirection } }
    val totalBorrowed = remember(loans) { loans.filter { it.direction == "BORROWED" && it.status == "ACTIVE" }.sumOf { it.remainingAmount } }
    val totalLent = remember(loans) { loans.filter { it.direction == "LENT" && it.status == "ACTIVE" }.sumOf { it.remainingAmount } }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(shape = MaterialTheme.shapes.medium, color = fin.expenseContainer, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.borrowed, style = MaterialTheme.typography.labelSmall, color = fin.expense)
                        Text(Formatters.inr(totalBorrowed), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fin.expense)
                    }
                }
                Surface(shape = MaterialTheme.shapes.medium, color = fin.incomeContainer, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.lent, style = MaterialTheme.typography.labelSmall, color = fin.income)
                        Text(Formatters.inr(totalLent), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fin.income)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tabDirection == "BORROWED", onClick = { tabDirection = "BORROWED" }, label = { Text(s.borrowed) })
                    FilterChip(selected = tabDirection == "LENT", onClick = { tabDirection = "LENT" }, label = { Text(s.lent) })
                }
                FilledTonalButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_loan_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.addLoan)
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLedgerCard(
                    title = if (tabDirection == "BORROWED") "No loans borrowed" else "No money lent",
                    hint = "Track home loans, personal borrowings, or money lent to relatives.",
                    actionLabel = s.addLoan,
                    onAction = { showAddDialog = true },
                )
            }
        } else {
            items(filtered, key = { it.id }) { loan ->
                val ratio = if (loan.principalAmount > 0) (loan.paidAmount / loan.principalAmount).toFloat() else 0f
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loan.partyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${s.interestRate}: ${loan.interestRate}%  •  Due ${Formatters.dateMedium(loan.dueDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                text = if (loan.status == LoanStatus.PAID_OFF.name) s.paidOff else s.active,
                                color = if (loan.status == LoanStatus.PAID_OFF.name) fin.income else fin.warning,
                                containerColor = if (loan.status == LoanStatus.PAID_OFF.name) fin.incomeContainer else fin.warningContainer,
                            )
                        }
                        BudgetProgressBar(ratio.coerceIn(0f, 1f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.principal}: ${Formatters.inr(loan.principalAmount)}", style = MaterialTheme.typography.labelSmall)
                            Text("${s.paid}: ${Formatters.inr(loan.paidAmount)}", style = MaterialTheme.typography.labelSmall, color = fin.income)
                            Text("${s.remaining}: ${Formatters.inr(loan.remainingAmount)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fin.expense)
                        }
                        if (loan.emiAmount > 0) {
                            Text("${s.emiAmount}: ${Formatters.inr(loan.emiAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        if (loan.paymentHistory.isNotEmpty()) {
                            val latest = loan.paymentHistory.first().split("|")
                            if (latest.size >= 3) {
                                Text(
                                    "Last: ${Formatters.inr(latest[0].toDoubleOrNull() ?: 0.0)} on ${Formatters.dateShort(latest[1].toLongOrNull() ?: 0L)} (${latest[2]})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (loan.status == LoanStatus.ACTIVE.name) {
                                TextButton(onClick = { payingLoan = loan }) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.recordPayment)
                                }
                            }
                            IconButton(onClick = { onDeleteLoan(loan.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var party by remember { mutableStateOf("") }
        var principal by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("0") }
        var emi by remember { mutableStateOf("0") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.addLoan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = party, onValueChange = { party = it }, label = { Text("Person / Bank Name") }, singleLine = true)
                    OutlinedTextField(value = principal, onValueChange = { principal = it }, label = { Text(s.principal) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text(s.interestRate) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = emi, onValueChange = { emi = it }, label = { Text(s.emiAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = principal.toDoubleOrNull() ?: 0.0
                    if (party.isNotBlank() && p > 0) {
                        val now = System.currentTimeMillis()
                        onSaveLoan(
                            Loan(
                                partyName = party.trim(),
                                direction = tabDirection,
                                principalAmount = p,
                                interestRate = rate.toDoubleOrNull() ?: 0.0,
                                emiAmount = emi.toDoubleOrNull() ?: 0.0,
                                loanDateMillis = now,
                                dueDateMillis = now + 86_400_000L * 365,
                                notes = notes.trim(),
                            ),
                            null,
                        )
                        showAddDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } },
        )
    }

    payingLoan?.let { loan ->
        var amtText by remember { mutableStateOf(if (loan.emiAmount > 0) loan.emiAmount.toString().removeSuffix(".0") else "") }
        var note by remember { mutableStateOf("EMI / Repayment") }
        AlertDialog(
            onDismissRequest = { payingLoan = null },
            title = { Text("${s.recordPayment} — ${loan.partyName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.remaining}: ${Formatters.inr(loan.remainingAmount)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(s.amount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.notes) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtText.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onRecordPayment(loan, amt, note)
                        payingLoan = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { payingLoan = null }) { Text(s.cancel) } },
        )
    }
}
