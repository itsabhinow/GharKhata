package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.FamilyMember
import com.example.data.MemberRole
import com.example.data.Transaction
import com.example.data.TransactionType
import com.example.ui.components.StatusPill
import com.example.ui.theme.financialColors

@Composable
fun FamilyMembersScreen(
    members: List<FamilyMember>,
    transactions: List<Transaction>,
    onSaveMember: (FamilyMember, String?) -> Unit,
    onDeleteMember: (String) -> Unit,
    onFilterByMember: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    var editing by remember { mutableStateOf<FamilyMember?>(null) }
    var showDialog by remember { mutableStateOf(false) }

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
                Text(s.navFamily, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(
                    onClick = { editing = null; showDialog = true },
                    modifier = Modifier.testTag("add_member_button"),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.addMember)
                }
            }
        }

        items(members, key = { it.id }) { member ->
            val mIncome = transactions.filter { it.memberId == member.id && it.type == TransactionType.INCOME.name }.sumOf { it.amount }
            val mExpense = transactions.filter { it.memberId == member.id && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
            val mSavings = (if (mIncome > 0) mIncome else member.monthlyIncome) - mExpense
            val avatarColor = Formatters.parseColor(member.avatarColorHex)

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (member.photoUri.isNotBlank()) {
                            AsyncImage(
                                model = member.photoUri,
                                contentDescription = member.name,
                                modifier = Modifier.size(48.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(avatarColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    member.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    text = if (member.role == MemberRole.ADMIN.name) s.roleAdmin else s.roleMember,
                                    color = if (member.role == MemberRole.ADMIN.name) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    containerColor = if (member.role == MemberRole.ADMIN.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                            Text(member.relationship, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { editing = member; showDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                        }
                        if (members.size > 1) {
                            IconButton(onClick = { onDeleteMember(member.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(18.dp), tint = fin.expense)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MemberMiniStat(s.income, Formatters.compactInr(if (mIncome > 0) mIncome else member.monthlyIncome), fin.income, Modifier.weight(1f))
                        MemberMiniStat(s.personalExpenses, Formatters.compactInr(mExpense), fin.expense, Modifier.weight(1f))
                        MemberMiniStat(s.personalSavings, Formatters.compactInr(mSavings), if (mSavings >= 0) fin.income else fin.expense, Modifier.weight(1f))
                    }

                    TextButton(
                        onClick = { onFilterByMember(member.id) },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(s.filterTransactions)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showDialog) {
        MemberEditorDialog(
            editing = editing,
            onDismiss = { showDialog = false },
            onSave = { mem -> onSaveMember(mem, editing?.id); showDialog = false },
        )
    }
}

@Composable
private fun MemberMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun MemberEditorDialog(
    editing: FamilyMember?,
    onDismiss: () -> Unit,
    onSave: (FamilyMember) -> Unit,
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var relation by remember { mutableStateOf(editing?.relationship ?: "") }
    var incomeText by remember { mutableStateOf(editing?.monthlyIncome?.toString()?.removeSuffix(".0") ?: "0") }
    var role by remember { mutableStateOf(editing?.role ?: MemberRole.MEMBER.name) }
    var photoUri by remember { mutableStateOf(editing?.photoUri ?: "") }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }
    val colors = listOf("#0A1E3D", "#1E40AF", "#10B981", "#7C3AED", "#EA580C", "#DB2777")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) s.addMember else "${s.edit} ${editing.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text(s.relationship) }, singleLine = true)
                OutlinedTextField(
                    value = incomeText,
                    onValueChange = { incomeText = it },
                    label = { Text(s.monthlyIncome) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = role == MemberRole.ADMIN.name, onClick = { role = MemberRole.ADMIN.name }, label = { Text(s.roleAdmin) })
                    FilterChip(selected = role == MemberRole.MEMBER.name, onClick = { role = MemberRole.MEMBER.name }, label = { Text(s.roleMember) })
                }
                OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri.isNotBlank()) "Photo selected" else "Pick Profile Photo")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(
                        FamilyMember(
                            name = name.trim(),
                            relationship = relation.trim().ifBlank { "Family" },
                            role = role,
                            monthlyIncome = incomeText.toDoubleOrNull() ?: 0.0,
                            avatarColorHex = editing?.avatarColorHex ?: colors.random(),
                            photoUri = photoUri,
                        )
                    )
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
