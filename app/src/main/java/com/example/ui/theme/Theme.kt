package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val OceanTealLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmeraldPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = OchreTertiary,
    onTertiary = OnOchreTertiary,
    tertiaryContainer = OchreContainer,
    onTertiaryContainer = OnOchreContainer,
    background = LedgerBackground,
    onBackground = LedgerOnSurface,
    surface = LedgerSurface,
    onSurface = LedgerOnSurface,
    surfaceVariant = LedgerSurfaceContainer,
    onSurfaceVariant = LedgerOnSurfaceVariant,
    surfaceContainerLowest = OnEmeraldPrimary,
    surfaceContainerLow = LedgerSurfaceLow,
    surfaceContainer = LedgerSurfaceContainer,
    surfaceContainerHigh = LedgerSurfaceHigh,
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val OceanTealDarkColorScheme = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = OnEmeraldDarkPrimary,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = OnEmeraldDarkContainer,
    secondary = TerracottaDarkSecondary,
    onSecondary = OnTerracottaDarkSecondary,
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = OnTerracottaDarkContainer,
    tertiary = OchreDarkTertiary,
    onTertiary = OnOchreDarkTertiary,
    tertiaryContainer = OchreDarkContainer,
    onTertiaryContainer = OnOchreDarkContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val RoyalIndigoLightColorScheme = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E9FA),
    onPrimaryContainer = Color(0xFF141D57),
    secondary = Color(0xFFC76E00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEFC7),
    onSecondaryContainer = Color(0xFF4A2800),
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8F3EF),
    onTertiaryContainer = Color(0xFF003B34),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF181B29),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF181B29),
    surfaceVariant = Color(0xFFECEFF8),
    onSurfaceVariant = Color(0xFF4E556B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFECEFF8),
    surfaceContainerHigh = Color(0xFFE1E5F2),
    outline = Color(0xFF757D96),
    outlineVariant = Color(0xFFD0D6E8),
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val RoyalIndigoDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA7B7FF),
    onPrimary = Color(0xFF141D57),
    primaryContainer = Color(0xFF283593),
    onPrimaryContainer = Color(0xFFE5E9FA),
    secondary = Color(0xFFFFC670),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF7D4400),
    onSecondaryContainer = Color(0xFFFFEFC7),
    tertiary = Color(0xFF7CE3D4),
    onTertiary = Color(0xFF003B34),
    tertiaryContainer = Color(0xFF00574D),
    onTertiaryContainer = Color(0xFFD8F3EF),
    background = Color(0xFF11131D),
    onBackground = Color(0xFFEEF1FA),
    surface = Color(0xFF11131D),
    onSurface = Color(0xFFEEF1FA),
    surfaceVariant = Color(0xFF222638),
    onSurfaceVariant = Color(0xFFC3C9DC),
    surfaceContainerLowest = Color(0xFF11131D),
    surfaceContainerLow = Color(0xFF191C2A),
    surfaceContainer = Color(0xFF222638),
    surfaceContainerHigh = Color(0xFF2D3248),
    outline = Color(0xFF8C93AC),
    outlineVariant = Color(0xFF3D435C),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val ForestEmeraldLightColorScheme = lightColorScheme(
    primary = Color(0xFF166D4B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCF4E6),
    onPrimaryContainer = Color(0xFF053B24),
    secondary = Color(0xFFB85626),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE9DD),
    onSecondaryContainer = Color(0xFF4D1E07),
    tertiary = Color(0xFF335C75),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE1EEF6),
    onTertiaryContainer = Color(0xFF122C3B),
    background = Color(0xFFF6FAF7),
    onBackground = Color(0xFF15201A),
    surface = Color(0xFFF6FAF7),
    onSurface = Color(0xFF15201A),
    surfaceVariant = Color(0xFFEAF2EC),
    onSurfaceVariant = Color(0xFF495A50),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEAF2EC),
    surfaceContainerHigh = Color(0xFFDDE9E1),
    outline = Color(0xFF6E8276),
    outlineVariant = Color(0xFFCCDBD1),
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val ForestEmeraldDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FE0B5),
    onPrimary = Color(0xFF053B24),
    primaryContainer = Color(0xFF0C5236),
    onPrimaryContainer = Color(0xFFDCF4E6),
    secondary = Color(0xFFFFB794),
    onSecondary = Color(0xFF4D1E07),
    secondaryContainer = Color(0xFF7C3512),
    onSecondaryContainer = Color(0xFFFCE9DD),
    tertiary = Color(0xFFA2CBE4),
    onTertiary = Color(0xFF122C3B),
    tertiaryContainer = Color(0xFF234457),
    onTertiaryContainer = Color(0xFFE1EEF6),
    background = Color(0xFF101713),
    onBackground = Color(0xFFEDF5F0),
    surface = Color(0xFF101713),
    onSurface = Color(0xFFEDF5F0),
    surfaceVariant = Color(0xFF202B24),
    onSurfaceVariant = Color(0xFFBFCFC5),
    surfaceContainerLowest = Color(0xFF101713),
    surfaceContainerLow = Color(0xFF17211B),
    surfaceContainer = Color(0xFF202B24),
    surfaceContainerHigh = Color(0xFF2B3830),
    outline = Color(0xFF889A8F),
    outlineVariant = Color(0xFF394940),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val FacebookBlueLightColorScheme = lightColorScheme(
    primary = Color(0xFF1877F2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = Color(0xFF0B3D91),
    secondary = Color(0xFF36A420),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F7E5),
    onSecondaryContainer = Color(0xFF134D0B),
    tertiary = Color(0xFF3B5998),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE9EEF8),
    onTertiaryContainer = Color(0xFF1D2F57),
    background = Color(0xFFF0F2F5),
    onBackground = Color(0xFF1C1E21),
    surface = Color(0xFFF0F2F5),
    onSurface = Color(0xFF1C1E21),
    surfaceVariant = Color(0xFFE4E6EB),
    onSurfaceVariant = Color(0xFF606770),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFE9EBEE),
    surfaceContainerHigh = Color(0xFFE4E6EB),
    outline = Color(0xFF8D949E),
    outlineVariant = Color(0xFFDADDE1),
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val FacebookBlueDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4599FF),
    onPrimary = Color(0xFF002454),
    primaryContainer = Color(0xFF1D3C6B),
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = Color(0xFF5AD048),
    onSecondary = Color(0xFF0B3305),
    secondaryContainer = Color(0xFF1F4E17),
    onSecondaryContainer = Color(0xFFDDF7D9),
    tertiary = Color(0xFF9EB5EA),
    onTertiary = Color(0xFF16274D),
    tertiaryContainer = Color(0xFF283D6E),
    onTertiaryContainer = Color(0xFFE3ECFF),
    background = Color(0xFF18191A),
    onBackground = Color(0xFFE4E6EB),
    surface = Color(0xFF18191A),
    onSurface = Color(0xFFE4E6EB),
    surfaceVariant = Color(0xFF242526),
    onSurfaceVariant = Color(0xFFB0B3B8),
    surfaceContainerLowest = Color(0xFF18191A),
    surfaceContainerLow = Color(0xFF242526),
    surfaceContainer = Color(0xFF303234),
    surfaceContainerHigh = Color(0xFF3A3B3C),
    outline = Color(0xFF8A8D91),
    outlineVariant = Color(0xFF3E4042),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

fun colorSchemeForPalette(palette: AppThemePalette, darkTheme: Boolean): ColorScheme = when (palette) {
    AppThemePalette.FACEBOOK_BLUE -> if (darkTheme) FacebookBlueDarkColorScheme else FacebookBlueLightColorScheme
    AppThemePalette.OCEAN_TEAL -> if (darkTheme) OceanTealDarkColorScheme else OceanTealLightColorScheme
    AppThemePalette.ROYAL_INDIGO -> if (darkTheme) RoyalIndigoDarkColorScheme else RoyalIndigoLightColorScheme
    AppThemePalette.FOREST_EMERALD -> if (darkTheme) ForestEmeraldDarkColorScheme else ForestEmeraldLightColorScheme
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun ShikkhaKhataTheme(
    palette: AppThemePalette = AppThemePalette.FACEBOOK_BLUE,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = colorSchemeForPalette(palette, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
