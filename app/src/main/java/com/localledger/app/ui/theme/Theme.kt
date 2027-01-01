package com.localledger.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private fun c(hex: Long) = Color(0xFF000000 or hex)

data class LedgerColors(
    val background: Color, val surface: Color, val band: Color, val subrow: Color,
    val border: Color, val strongBorder: Color, val vline: Color,
    val text: Color, val secondary: Color, val tertiary: Color,
    val accent: Color, val accentSoft: Color, val accentText: Color, val chip: Color,
    val expense: Color, val income: Color, val transfer: Color, val saving: Color,
    val advance: Color, val advanceBg: Color, val advanceAmount: Color,
    val dock: Color, val dockBorder: Color, val dockVline: Color, val dockLabel: Color,
    val dockExpense: Color, val dockIncome: Color, val dockSaving: Color,
    val mineBar: Color, val mineBg: Color, val mineText: Color,
)

private val Light = LedgerColors(
    c(0xFFFFFF), c(0xFFFFFF), c(0xEFF4F3), c(0xF6FAF9),
    c(0xDCE7E4), c(0xC2D4CF), c(0xE4EEEB),
    c(0x132220), c(0x4E635F), c(0x7A908B),
    c(0x0F766E), c(0xE6F4F1), c(0xFFFFFF), c(0xEDF2F1),
    c(0xD13B3E), c(0x1D6FE2), c(0x475569), c(0x15803D),
    c(0xA17400), c(0xFDF6D8), c(0xD99B00),
    c(0xD8EAE5), c(0xA8CEC5), c(0xBAD5CE), c(0x395752),
    c(0xC82D31), c(0x1A5FC4), c(0x147236),
    c(0x94A3B8), c(0xEAF0EE), c(0x3E524E),
)

private val Dark = LedgerColors(
    c(0x121414), c(0x171A1A), c(0x1F2423), c(0x1B201F),
    c(0x2A3332), c(0x3B4745), c(0x252C2B),
    c(0xEDF2F1), c(0xA1B2AE), c(0x71837F),
    c(0x2DD4BF), c(0x14302C), c(0x0C1A18), c(0x252C2B),
    c(0xF87171), c(0x60A5FA), c(0x9AA8A5), c(0x4ADE80),
    c(0xEAB308), c(0x332B10), c(0xFACC15),
    c(0x1A2B28), c(0x2D4D47), c(0x26403B), c(0x98BCB5),
    c(0xF87171), c(0x60A5FA), c(0x4ADE80),
    c(0x64748B), c(0x252D2C), c(0xC5D1CE),
)

val LocalLedgerColors = staticCompositionLocalOf { Light }

@Composable
fun LocalLedgerTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val p = if (darkTheme) Dark else Light
    val scheme = if (darkTheme) darkColorScheme(
        primary = p.accent, onPrimary = p.accentText, primaryContainer = p.accentSoft,
        onPrimaryContainer = p.accent, secondary = p.accent, onSecondary = p.accentText,
        secondaryContainer = p.accentSoft, onSecondaryContainer = p.accent,
        tertiary = p.transfer, onTertiary = p.background, tertiaryContainer = p.chip, onTertiaryContainer = p.text,
        background = p.background, onBackground = p.text, surface = p.surface,
        onSurface = p.text, surfaceVariant = p.band, onSurfaceVariant = p.secondary,
        surfaceContainer = p.surface, surfaceContainerLow = p.background, surfaceContainerHigh = p.band,
        surfaceContainerHighest = p.chip, surfaceContainerLowest = p.background,
        outline = p.strongBorder, outlineVariant = p.border, error = p.expense,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.accentText, primaryContainer = p.accentSoft,
        onPrimaryContainer = p.accent, secondary = p.accent, onSecondary = p.accentText,
        secondaryContainer = p.accentSoft, onSecondaryContainer = p.accent,
        tertiary = p.transfer, onTertiary = p.surface, tertiaryContainer = p.chip, onTertiaryContainer = p.text,
        background = p.background, onBackground = p.text, surface = p.surface,
        onSurface = p.text, surfaceVariant = p.band, onSurfaceVariant = p.secondary,
        surfaceContainer = p.surface, surfaceContainerLow = p.surface, surfaceContainerHigh = p.band,
        surfaceContainerHighest = p.chip, surfaceContainerLowest = p.surface,
        outline = p.strongBorder, outlineVariant = p.border, error = p.expense,
    )
    CompositionLocalProvider(LocalLedgerColors provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
