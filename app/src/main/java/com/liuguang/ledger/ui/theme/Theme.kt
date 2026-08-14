package com.liuguang.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalDarkTheme = staticCompositionLocalOf { false }

// Salt UI 风格核心色
val AccentBlue = Color(0xFF0470E6)
val AccentBlueDark = Color(0xFF0088FF)
val GlassBlue = AccentBlue
val GlassPurple = Color(0xFF3A8CFF)
val AccentGradient = listOf(GlassBlue, GlassPurple)

val ExpenseRedLight = Color(0xFFC42B1C)
val ExpenseRedDark = Color(0xFFFF99A4)
val IncomeGreenLight = Color(0xFF0E8A00)
val IncomeGreenDark = Color(0xFFB8F2A9)

val ExpenseRed: Color
    @Composable
    get() = if (LocalDarkTheme.current) ExpenseRedDark else ExpenseRedLight

val IncomeGreen: Color
    @Composable
    get() = if (LocalDarkTheme.current) IncomeGreenDark else IncomeGreenLight

private val LightColors = lightColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E6FF),
    onPrimaryContainer = Color(0xFF073B78),
    secondary = Color(0xFF5A7BA6),
    onSecondary = Color.White,
    background = Color(0xFFF3F3F3),
    onBackground = Color(0xFF1E1715),
    surface = Color(0xFFFCFCFC),
    onSurface = Color(0xFF1E1715),
    surfaceVariant = Color(0xFFE4E4E4),
    onSurfaceVariant = Color(0xFF8C8C8C),
    outline = Color(0x268C8C8C),
    error = ExpenseRedLight
)

private val DarkColors = darkColorScheme(
    primary = AccentBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B3D75),
    onPrimaryContainer = Color(0xFFD7E6FF),
    secondary = Color(0xFF7DA6D8),
    onSecondary = Color(0xFF06243F),
    background = Color(0xFF202020),
    onBackground = Color(0xFFEBEEF1),
    surface = Color(0xFF2A2A2A),
    onSurface = Color(0xFFEBEEF1),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xBFE1E6EB),
    outline = Color(0x1AE1E6EB),
    error = ExpenseRedDark
)

@Composable
fun LiuguangTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = scheme
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
            content()
        }
    }
}
