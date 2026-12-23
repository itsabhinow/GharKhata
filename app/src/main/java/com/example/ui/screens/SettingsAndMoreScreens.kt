package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.core.LocalAppStrings
import com.example.data.*
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.financialColors

enum class AppDestination {
    DASHBOARD, TRANSACTIONS, ACCOUNTS, FAMILY, BUDGET, LOANS, BILLS, GOALS, REPORTS, SETTINGS, MORE
}

@Composable
fun MoreHubScreen(
    onNavigate: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val items = listOf(
        Triple(AppDestination.FAMILY, s.navFamily, Icons.Rounded.Groups),
        Triple(AppDestination.BUDGET, s.navBudget, Icons.Rounded.PieChart),
        Triple(AppDestination.LOANS, s.navLoans, Icons.Rounded.AccountBalance),
        Triple(AppDestination.BILLS, s.navBills, Icons.Rounded.EventRepeat),
        Triple(AppDestination.GOALS, s.navGoals, Icons.Rounded.Savings),
        Triple(AppDestination.REPORTS, s.navReports, Icons.Rounded.Assessment),
        Triple(AppDestination.SETTINGS, s.navSettings, Icons.Rounded.Settings),
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = if (s.isHindi) "सभी मॉड्यूल" else "All Modules",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(items) { (dest, label, icon) ->
            Surface(
                onClick = { onNavigate(dest) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().testTag("hub_item_${dest.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    email: String,
    displayName: String,
    language: String,
    themeMode: ThemeMode,
    sampleDataSeeded: Boolean,
    accounts: List<Account>,
    members: List<FamilyMember>,
    transactions: List<Transaction>,
    loans: List<Loan>,
    bills: List<RecurringBill>,
    goals: List<SavingsGoal>,
    onLanguageChange: (String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLoadDemo: () -> Unit,
    onRemoveDemo: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Account Info
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(RoyalBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName.ifBlank { "Family Account" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(s.cloudSynced, style = MaterialTheme.typography.labelSmall, color = fin.income)
                    }
                }
            }
        }

        // Language Toggle
        item {
            SettingsCard(title = s.language, icon = Icons.Rounded.Translate) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = language == "en",
                        onClick = { onLanguageChange("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en_chip"),
                    )
                    FilterChip(
                        selected = language == "hi",
                        onClick = { onLanguageChange("hi") },
                        label = { Text("हिंदी (Hindi)") },
                        modifier = Modifier.testTag("lang_hi_chip"),
                    )
                }
            }
        }

        // Theme Toggle
        item {
            SettingsCard(title = s.theme, icon = Icons.Rounded.DarkMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = themeMode == ThemeMode.SYSTEM, onClick = { onThemeChange(ThemeMode.SYSTEM) }, label = { Text(s.themeSystem) })
                    FilterChip(selected = themeMode == ThemeMode.LIGHT, onClick = { onThemeChange(ThemeMode.LIGHT) }, label = { Text(s.themeLight) })
                    FilterChip(selected = themeMode == ThemeMode.DARK, onClick = { onThemeChange(ThemeMode.DARK) }, label = { Text(s.themeDark) })
                }
            }
        }

        // Backup & Demo Data
        item {
            SettingsCard(title = s.demoData, icon = Icons.Rounded.Dataset) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (s.isHindi) "चार्ट और सुविधाएँ देखने के लिए डेमो डेटा लोड करें, और कभी भी एक टैप में हटाएं।"
                        else "Load demonstration family records to explore charts, or remove all demo data anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onLoadDemo, modifier = Modifier.testTag("load_demo_button")) {
                            Text(s.loadDemoData)
                        }
                        if (sampleDataSeeded) {
                            OutlinedButton(onClick = onRemoveDemo, modifier = Modifier.testTag("remove_demo_button")) {
                                Text(s.removeDemoData, color = fin.expense)
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = s.exportBackup, icon = Icons.Rounded.Backup) {
                OutlinedButton(
                    onClick = { ExportHelper.exportJsonBackup(context, accounts, members, transactions, loans, bills, goals) },
                    modifier = Modifier.fillMaxWidth().testTag("export_json_backup_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.exportBackup)
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = fin.expenseContainer, contentColor = fin.expense),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(s.signOut, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
