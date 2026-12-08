package com.balance.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

private val Amber = Color(0xFFF5B700)

private val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF241A00),
    primaryContainer = Color(0xFF3A2C00),
    onPrimaryContainer = Color(0xFFFFDF8C),
    secondary = Color(0xFFD9C48F),
    onSecondary = Color(0xFF241A00),
    secondaryContainer = Color(0xFF2B2720),
    onSecondaryContainer = Color(0xFFEDE1C4),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F1F1),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF1F1F1),
    surfaceVariant = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFF9E9E9E),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF1F1F1F),
    surfaceContainerHighest = Color(0xFF292929),
    surfaceBright = Color(0xFF2E2E2E),
    surfaceDim = Color(0xFF000000),
    outline = Color(0xFF3D3D3D),
    outlineVariant = Color(0xFF262626),
    error = Color(0xFFFF7A70),
    onError = Color(0xFF2B0000),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A6500),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE08A),
    onPrimaryContainer = Color(0xFF2A1F00),
    secondary = Color(0xFF6B5D3F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E6C8),
    onSecondaryContainer = Color(0xFF241A04),
    background = Color(0xFFF5F5F2),
    onBackground = Color(0xFF151515),
    surface = Color(0xFFF5F5F2),
    onSurface = Color(0xFF151515),
    surfaceVariant = Color(0xFFE7E5DF),
    onSurfaceVariant = Color(0xFF5F5E5A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFBF9),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEFEEEA),
    surfaceContainerHighest = Color(0xFFE7E5DF),
    outline = Color(0xFFC9C7C0),
    outlineVariant = Color(0xFFE3E1DB),
    error = Color(0xFFC62828),
)

@Immutable
data class LedgerColors(
    val positive: Color,
    val negative: Color,
    val positiveContainer: Color,
    val negativeContainer: Color,
    val onPositiveContainer: Color,
    val onNegativeContainer: Color,
)

private val DarkLedger = LedgerColors(
    positive = Color(0xFF4ADE80),
    negative = Color(0xFFFF7A70),
    positiveContainer = Color(0xFF0F2A1A),
    negativeContainer = Color(0xFF32130F),
    onPositiveContainer = Color(0xFFA7F3C0),
    onNegativeContainer = Color(0xFFFFB9B2),
)

private val LightLedger = LedgerColors(
    positive = Color(0xFF15803D),
    negative = Color(0xFFC62828),
    positiveContainer = Color(0xFFDCFCE7),
    negativeContainer = Color(0xFFFDE2E0),
    onPositiveContainer = Color(0xFF14532D),
    onNegativeContainer = Color(0xFF7F1D1D),
)

val LocalLedgerColors = staticCompositionLocalOf { DarkLedger }

private val BaseTypography = Typography()
private val AppTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineLarge = BaseTypography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

/** Tabular figures so amounts line up in columns. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

object BalanceTheme {
    val ledger: LedgerColors
        @Composable get() = LocalLedgerColors.current
}

@Composable
fun BalanceTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLedgerColors provides if (darkTheme) DarkLedger else LightLedger) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}
