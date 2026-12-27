package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.JiggyAppTheme
import com.example.model.ThemeModePreference

// 1. Royal Heritage (Warm Terracotta, Cobalt & Sandstone)
private val HeritageLightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFADAD1),
    onPrimaryContainer = Color(0xFF4A1306),
    secondary = CobaltGrid,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E5FA),
    onSecondaryContainer = Color(0xFF0A2547),
    tertiary = BurnishedGold,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAEBCC),
    onTertiaryContainer = Color(0xFF3F2A00),
    background = SandstoneIvory,
    onBackground = CarvedTeak,
    surface = WarmParchment,
    onSurface = CarvedTeak,
    surfaceVariant = SoftLinen,
    onSurfaceVariant = Color(0xFF624739),
    outline = Color(0xFFD4C1AB)
)

private val HeritageDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF08064),
    onPrimary = Color(0xFF3E0F03),
    primaryContainer = Color(0xFF7B2410),
    onPrimaryContainer = Color(0xFFFFDBD2),
    secondary = Color(0xFF7AAEEB),
    onSecondary = Color(0xFF0A2444),
    secondaryContainer = Color(0xFF173A66),
    onSecondaryContainer = Color(0xFFD6E5FA),
    tertiary = BrightGold,
    onTertiary = Color(0xFF382400),
    tertiaryContainer = Color(0xFF5D4008),
    onTertiaryContainer = Color(0xFFFFE7B8),
    background = Color(0xFF1E1009),
    onBackground = Color(0xFFF5EAE0),
    surface = Color(0xFF2D190F),
    onSurface = Color(0xFFF5EAE0),
    surfaceVariant = Color(0xFF41271B),
    onSurfaceVariant = Color(0xFFD6C2B2),
    outline = Color(0xFF6E4E3D)
)

// 2. Emerald Palace (Deep Jade, Antique Brass & Alabaster)
private val EmeraldLightColorScheme = lightColorScheme(
    primary = Color(0xFF0E6B4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EFE0),
    onPrimaryContainer = Color(0xFF042D20),
    secondary = Color(0xFF9A6B1E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF9E6BF),
    onSecondaryContainer = Color(0xFF362200),
    tertiary = Color(0xFF1E5AA8),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9E7FC),
    onTertiaryContainer = Color(0xFF09244A),
    background = Color(0xFFEEF6F2),
    onBackground = Color(0xFF12261E),
    surface = Color(0xFFF8FCF9),
    onSurface = Color(0xFF12261E),
    surfaceVariant = Color(0xFFDDEAE3),
    onSurfaceVariant = Color(0xFF3B574C),
    outline = Color(0xFFB0C9BD)
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4FD1A1),
    onPrimary = Color(0xFF032D1F),
    primaryContainer = Color(0xFF0D4D38),
    onPrimaryContainer = Color(0xFFC4F7E2),
    secondary = Color(0xFFE7B85A),
    onSecondary = Color(0xFF382400),
    secondaryContainer = Color(0xFF59400E),
    onSecondaryContainer = Color(0xFFFCE9BF),
    tertiary = Color(0xFF7EB5FA),
    onTertiary = Color(0xFF0A2444),
    tertiaryContainer = Color(0xFF1A3F6E),
    onTertiaryContainer = Color(0xFFD9E7FC),
    background = Color(0xFF0B1914),
    onBackground = Color(0xFFE3F2EB),
    surface = Color(0xFF142921),
    onSurface = Color(0xFFE3F2EB),
    surfaceVariant = Color(0xFF1F3B30),
    onSurfaceVariant = Color(0xFFB3CEC2),
    outline = Color(0xFF3D6153)
)

// 3. Midnight Indigo (Royal Sapphire, Rose Crimson & Starlight Gold)
private val SapphireLightColorScheme = lightColorScheme(
    primary = Color(0xFF28469A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE3FA),
    onPrimaryContainer = Color(0xFF0C1A4A),
    secondary = Color(0xFFB83254),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCD9E1),
    onSecondaryContainer = Color(0xFF4A0A1B),
    tertiary = Color(0xFFB47922),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAE8C5),
    onTertiaryContainer = Color(0xFF3D2600),
    background = Color(0xFFEFF3FA),
    onBackground = Color(0xFF131D38),
    surface = Color(0xFFFAFBFD),
    onSurface = Color(0xFF131D38),
    surfaceVariant = Color(0xFFE0E7F4),
    onSurfaceVariant = Color(0xFF434E6B),
    outline = Color(0xFFB9C4DC)
)

private val SapphireDarkColorScheme = darkColorScheme(
    primary = Color(0xFF86A8FF),
    onPrimary = Color(0xFF0D2052),
    primaryContainer = Color(0xFF233A7D),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFFF7A98),
    onSecondary = Color(0xFF4A0A1B),
    secondaryContainer = Color(0xFF781B35),
    onSecondaryContainer = Color(0xFFFFD9E1),
    tertiary = Color(0xFFF5C451),
    onTertiary = Color(0xFF382400),
    tertiaryContainer = Color(0xFF5A4109),
    onTertiaryContainer = Color(0xFFFFEAB5),
    background = Color(0xFF0C1222),
    onBackground = Color(0xFFE8EEFA),
    surface = Color(0xFF162038),
    onSurface = Color(0xFFE8EEFA),
    surfaceVariant = Color(0xFF223052),
    onSurfaceVariant = Color(0xFFB8C4DF),
    outline = Color(0xFF44557D)
)

fun colorSchemeFor(appTheme: JiggyAppTheme, darkTheme: Boolean): ColorScheme = when (appTheme) {
    JiggyAppTheme.HERITAGE_TERRACOTTA -> if (darkTheme) HeritageDarkColorScheme else HeritageLightColorScheme
    JiggyAppTheme.EMERALD_PALACE -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
    JiggyAppTheme.ROYAL_SAPPHIRE -> if (darkTheme) SapphireDarkColorScheme else SapphireLightColorScheme
}

@Composable
fun isThemeDark(mode: ThemeModePreference): Boolean = when (mode) {
    ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
    ThemeModePreference.LIGHT -> false
    ThemeModePreference.DARK -> true
}

@Composable
fun JiggyTheme(
    appTheme: JiggyAppTheme = JiggyAppTheme.EMERALD_PALACE,
    themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = isThemeDark(themeMode)
    val colorScheme = colorSchemeFor(appTheme, dark)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = JiggyTypography,
        content = content
    )
}
