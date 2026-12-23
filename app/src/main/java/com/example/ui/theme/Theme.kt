package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class FinancialColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val isDark: Boolean,
)

private val LightFinancialColors = FinancialColors(
    income = EmeraldDark,
    incomeContainer = EmeraldContainer,
    expense = ExpenseRed,
    expenseContainer = ExpenseRedContainer,
    warning = WarningAmber,
    warningContainer = WarningAmberContainer,
    transfer = TransferBlue,
    transferContainer = TransferBlueContainer,
    heroStart = DeepNavy,
    heroEnd = RoyalBlue,
    isDark = false,
)

private val DarkFinancialColors = FinancialColors(
    income = EmeraldGreen,
    incomeContainer = IncomeGreenContainerDark,
    expense = ExpenseRedDark,
    expenseContainer = ExpenseRedContainerDark,
    warning = WarningAmberDark,
    warningContainer = WarningAmberContainerDark,
    transfer = TransferBlueDark,
    transferContainer = TransferBlueContainerDark,
    heroStart = DeepNavyDark,
    heroEnd = Color(0xFF17367A),
    isDark = true,
)

val LocalFinancialColors = staticCompositionLocalOf { LightFinancialColors }

private val LightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = DeepNavy,
    secondary = RoyalBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = DeepNavy,
    tertiary = EmeraldGreen,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = ExpenseRedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = DeepNavyDark,
    primaryContainer = DeepNavyLight,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = RoyalBlueLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = EmeraldGreen,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = IncomeGreenContainerDark,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ExpenseRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = ExpenseRedContainerDark,
    onErrorContainer = Color(0xFFFECACA),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val MaterialTheme.financialColors: FinancialColors
    @Composable
    @ReadOnlyComposable
    get() = LocalFinancialColors.current

@Composable
fun GharKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHindi: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val finColors = if (darkTheme) DarkFinancialColors else LightFinancialColors
    val typography = buildAppTypography(isHindi)

    CompositionLocalProvider(LocalFinancialColors provides finColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
