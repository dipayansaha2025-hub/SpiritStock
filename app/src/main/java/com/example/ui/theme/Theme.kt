package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AmberGoldBright,
    onPrimary = Color(0xFF281800),
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = OnAmberContainerDark,
    secondary = CopperLight,
    onSecondary = Color(0xFF331100),
    secondaryContainer = CopperContainerDark,
    onSecondaryContainer = OnCopperContainerDark,
    tertiary = ProfitEmeraldDark,
    onTertiary = Color(0xFF002110),
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = OnSageContainerDark,
    background = EspressoBackground,
    onBackground = CreamInk,
    surface = EspressoSurface,
    onSurface = CreamInk,
    surfaceVariant = EspressoSurfaceVariant,
    onSurfaceVariant = CreamMuted,
    surfaceContainerLowest = EspressoBackground,
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoSurfaceVariant,
    surfaceContainerHigh = EspressoSurfaceHigh,
    outline = OutlineWarmDark,
    error = AlertCrimsonDark
)

private val LightColorScheme = lightColorScheme(
    primary = AmberGold,
    onPrimary = Color.White,
    primaryContainer = AmberContainerLight,
    onPrimaryContainer = OnAmberContainerLight,
    secondary = CopperAccent,
    onSecondary = Color.White,
    secondaryContainer = CopperContainerLight,
    onSecondaryContainer = OnCopperContainerLight,
    tertiary = SageOlive,
    onTertiary = Color.White,
    tertiaryContainer = SageContainerLight,
    onTertiaryContainer = OnSageContainerLight,
    background = CreamBackground,
    onBackground = InkDark,
    surface = CreamSurface,
    onSurface = InkDark,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = CreamSurface,
    surfaceContainer = CreamSurfaceVariant,
    surfaceContainerHigh = CreamSurfaceHigh,
    outline = OutlineWarmLight,
    error = AlertCrimsonLight
)

val BarLedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BarLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BarLedgerShapes,
        content = content
    )
}
