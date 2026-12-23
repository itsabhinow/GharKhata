package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Transaction
import com.example.ui.DashboardSummary
import com.example.ui.components.*
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.financialColors

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    recentTransactions: List<Transaction>,
    displayName: String,
    isSampleData: Boolean,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickTransfer: () -> Unit,
    onVoiceEntry: () -> Unit,
    onSeeAllTransactions: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onOpenBudget: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenGoals: () -> Unit,
    onLoadDemoData: () -> Unit,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val fin = MaterialTheme.financialColors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Greeting + Language Chip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (s.isHindi) "नमस्ते, ${displayName.substringBefore(" ")}" else "Hello, ${displayName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = s.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.testTag("dashboard_language_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = "Switch language", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = if (s.isHindi) "EN" else "हिं",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        // Hero Net Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(
                            listOf(fin.heroStart, fin.heroEnd)
                        )
                    )
                    .padding(20.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.availableBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        if (isSampleData) {
                            StatusPill(
                                text = "DEMO",
                                color = Color.White,
                                containerColor = Color.White.copy(alpha = 0.2f),
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(EmeraldGreen))
                                Text("LIVE", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = Formatters.inr(summary.availableBalance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HeroMiniStat(s.cashInHand, Formatters.compactInr(summary.cashInHand), Modifier.weight(1f))
                        HeroMiniStat(s.bankBalance, Formatters.compactInr(summary.bankBalance), Modifier.weight(1f))
                        HeroMiniStat(s.netWorth, Formatters.compactInr(summary.netWorth), Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionButton(
                    icon = Icons.Rounded.Add,
                    label = s.income,
                    color = fin.income,
                    bg = fin.incomeContainer,
                    onClick = onQuickAddIncome,
                    modifier = Modifier.weight(1f).testTag("quick_add_income_button"),
                )
                QuickActionButton(
                    icon = Icons.Rounded.Remove,
                    label = s.expense,
                    color = fin.expense,
                    bg = fin.expenseContainer,
                    onClick = onQuickAddExpense,
                    modifier = Modifier.weight(1f).testTag("quick_add_expense_button"),
                )
                QuickActionButton(
                    icon = Icons.Rounded.SwapHoriz,
                    label = s.transfer,
                    color = fin.transfer,
                    bg = fin.transferContainer,
                    onClick = onQuickTransfer,
                    modifier = Modifier.weight(1f).testTag("quick_transfer_button"),
                )
                QuickActionButton(
                    icon = Icons.Rounded.Mic,
                    label = if (s.isHindi) "बोलें" else "Voice",
                    color = MaterialTheme.colorScheme.secondary,
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onVoiceEntry,
                    modifier = Modifier.weight(1f).testTag("quick_voice_button"),
                )
            }
        }

        // Primary 2x2 KPI Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard(
                        label = s.totalIncome,
                        value = Formatters.inr(summary.monthIncome),
                        icon = Icons.Rounded.TrendingUp,
                        tint = fin.income,
                        containerTint = fin.incomeContainer,
                        subtitle = if (s.isHindi) "इस माह" else "This month",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = s.monthlyExpenses,
                        value = Formatters.inr(summary.monthExpense),
                        icon = Icons.Rounded.TrendingDown,
                        tint = fin.expense,
                        containerTint = fin.expenseContainer,
                        subtitle = if (s.isHindi) "इस माह" else "This month",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard(
                        label = s.totalSavings,
                        value = Formatters.inr(summary.monthSavings),
                        icon = Icons.Rounded.Savings,
                        tint = if (summary.monthSavings >= 0) fin.income else fin.expense,
                        containerTint = if (summary.monthSavings >= 0) fin.incomeContainer else fin.expenseContainer,
                        subtitle = "${Formatters.compactInr(summary.totalGoalsSaved)} ${s.savedAmount}",
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenGoals),
                    )
                    MetricCard(
                        label = s.pendingPayments,
                        value = Formatters.inr(summary.pendingBillsAmount),
                        icon = Icons.Rounded.EventRepeat,
                        tint = if (summary.overdueBillsCount > 0) fin.expense else fin.warning,
                        containerTint = if (summary.overdueBillsCount > 0) fin.expenseContainer else fin.warningContainer,
                        subtitle = if (summary.overdueBillsCount > 0) "${summary.overdueBillsCount} ${s.overdue}" else s.upcoming,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenBills),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard(
                        label = s.borrowed,
                        value = Formatters.compactInr(summary.borrowedRemaining),
                        icon = Icons.Rounded.MoneyOff,
                        tint = fin.expense,
                        containerTint = fin.expenseContainer,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenLoans),
                    )
                    MetricCard(
                        label = s.lent,
                        value = Formatters.compactInr(summary.lentRemaining),
                        icon = Icons.Rounded.Payments,
                        tint = fin.income,
                        containerTint = fin.incomeContainer,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenLoans),
                    )
                }
            }
        }

        // Monthly Budget Progress + Alert Badges (75%, 90%, 100%)
        item {
            val pct = (summary.budgetUsedPercent * 100).toInt()
            Surface(
                onClick = onOpenBudget,
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(s.monthlyBudget, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${Formatters.inr(summary.monthExpense)} / ${Formatters.inr(summary.monthlyBudget)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        when {
                            summary.budgetUsedPercent >= 1f -> StatusPill(s.budgetAlert100, fin.expense, fin.expenseContainer)
                            summary.budgetUsedPercent >= 0.9f -> StatusPill(s.budgetAlert90, Color(0xFFEA580C), Color(0xFFFFEDD5))
                            summary.budgetUsedPercent >= 0.75f -> StatusPill(s.budgetAlert75, fin.warning, fin.warningContainer)
                            else -> StatusPill("$pct%", fin.income, fin.incomeContainer)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BudgetProgressBar(ratio = summary.budgetUsedPercent)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${s.remainingBudget}: ${Formatters.inr(summary.remainingBudget)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (summary.remainingBudget >= 0) fin.income else fin.expense,
                        )
                        Text("$pct%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Chart 1: Income vs Expenses
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.incomeVsExpense, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseBarChart(
                        points = summary.monthlyTrend,
                        incomeLabel = s.income,
                        expenseLabel = s.expense,
                    )
                }
            }
        }

        // Chart 2: Category Donut Chart
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.categoryBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    CategoryDonutChart(
                        slices = summary.categorySlices,
                        centerLabel = if (s.isHindi) "मासिक खर्च" else "Spent",
                    )
                }
            }
        }

        // Chart 3: Daily Spending & Savings
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(s.dailySpending, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    DailySpendingAreaChart(points = summary.dailySpending)
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.monthlySavings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${s.yearlyOverview}: ${Formatters.compactInr(summary.yearIncome - summary.yearExpense)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.income,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    MonthlySavingsBarChart(points = summary.monthlyTrend)
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = s.recentTransactions,
                actionLabel = s.seeAll,
                onAction = onSeeAllTransactions,
            )
        }

        if (recentTransactions.isEmpty()) {
            item {
                EmptyLedgerCard(
                    actionLabel = s.loadDemoData,
                    onAction = onLoadDemoData,
                )
            }
        } else {
            items(recentTransactions.take(6), key = { it.id }) { tx ->
                TransactionRow(
                    tx = tx,
                    onClick = { onTransactionClick(tx) },
                )
            }
        }
    }
}

@Composable
private fun HeroMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    color: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
