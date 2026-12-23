package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.data.Account
import com.example.data.AccountType
import com.example.ui.theme.financialColors

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    balances: Map<String, Double>,
    onSaveAccount: (Account, String?) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onTransferClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val totalBalance = remember(accounts, balances) {
        accounts.sumOf { balances[it.id] ?: it.openingBalance }
    }
    val cashBal = remember(accounts, balances) {
        accounts.filter { it.accountType == AccountType.CASH.name }.sumOf { balances[it.id] ?: it.openingBalance }
    }
    val bankBal = totalBalance - cashBal

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(Brush.linearGradient(listOf(fin.heroStart, fin.heroEnd)))
                    .padding(20.dp),
            ) {
                Column {
                    Text(s.availableBalance, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    Text(Formatters.inr(totalBalance), style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("${s.cashInHand}: ${Formatters.compactInr(cashBal)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                        Text("${s.bankBalance}: ${Formatters.compactInr(bankBal)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = { editingAccount = null; showAddDialog = true }, modifier = Modifier.testTag("add_account_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.addAccount)
                        }
                        OutlinedButton(
                            onClick = onTransferClick,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.testTag("account_transfer_button"),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.transfer)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = s.internalTransferNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(accounts, key = { it.id }) { acc ->
            val current = balances[acc.id] ?: acc.openingBalance
            val accent = Formatters.parseColor(acc.colorHex)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Formatters.iconFor(acc.iconName), contentDescription = acc.accountType, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val sub = buildString {
                            append(acc.accountType)
                            if (acc.bankName.isNotBlank()) append(" • ${acc.bankName}")
                            if (acc.accountLast4.isNotBlank()) append(" ••${acc.accountLast4}")
                        }
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${s.openingBalance}: ${Formatters.inr(acc.openingBalance)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Formatters.inr(current),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (current >= 0) fin.income else fin.expense,
                        )
                        Row {
                            IconButton(onClick = { editingAccount = acc; showAddDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                            }
                            if (accounts.size > 1) {
                                IconButton(onClick = { onDeleteAccount(acc.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AccountEditorDialog(
            editing = editingAccount,
            onDismiss = { showAddDialog = false },
            onSave = { acc ->
                onSaveAccount(acc, editingAccount?.id)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun AccountEditorDialog(
    editing: Account?,
    onDismiss: () -> Unit,
    onSave: (Account) -> Unit,
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var bankName by remember { mutableStateOf(editing?.bankName ?: "") }
    var last4 by remember { mutableStateOf(editing?.accountLast4 ?: "") }
    var openingText by remember { mutableStateOf(editing?.openingBalance?.toString()?.removeSuffix(".0") ?: "0") }
    var accType by remember { mutableStateOf(editing?.accountType ?: AccountType.BANK.name) }

    val colorMap = mapOf("CASH" to "#10B981", "BANK" to "#1E40AF", "UPI" to "#7C3AED", "WALLET" to "#EA580C")
    val iconMap = mapOf("CASH" to "AccountBalanceWallet", "BANK" to "AccountBalance", "UPI" to "QrCode2", "WALLET" to "AccountBalanceWallet")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) s.addAccount else "${s.edit} ${editing.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.title) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(
                            selected = accType == t.name,
                            onClick = { accType = t.name },
                            label = { Text(t.name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text(s.openingBalance) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank / Wallet Name") }, singleLine = true)
                OutlinedTextField(value = last4, onValueChange = { if (it.length <= 4) last4 = it }, label = { Text("Last 4 Digits") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Account(
                                name = name.trim(),
                                accountType = accType,
                                openingBalance = openingText.toDoubleOrNull() ?: 0.0,
                                bankName = bankName.trim(),
                                accountLast4 = last4.trim(),
                                colorHex = colorMap[accType] ?: "#1E40AF",
                                iconName = iconMap[accType] ?: "AccountBalance",
                            )
                        )
                    }
                },
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
