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

private val LightColorScheme = lightColorScheme(
    primary = ResinTeal,
    onPrimary = Color.White,
    primaryContainer = ResinAquaContainer,
    onPrimaryContainer = OnResinAquaContainer,
    secondary = BurnishedGold,
    onSecondary = Color.White,
    secondaryContainer = BurnishedGoldContainer,
    onSecondaryContainer = OnBurnishedGoldContainer,
    tertiary = CoralBlossom,
    onTertiary = Color.White,
    tertiaryContainer = CoralBlossomContainer,
    onTertiaryContainer = OnCoralBlossomContainer,
    background = SandstoneBackground,
    onBackground = CharcoalInk,
    surface = WarmParchmentSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = WarmDivider,
    outlineVariant = WarmDivider
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkResinTeal,
    onPrimary = OnResinAquaContainer,
    primaryContainer = DarkResinTealContainer,
    onPrimaryContainer = ResinAquaContainer,
    secondary = DarkBurnishedGold,
    onSecondary = OnBurnishedGoldContainer,
    secondaryContainer = Color(0xFF4C3308),
    onSecondaryContainer = BurnishedGoldContainer,
    tertiary = DarkCoralBlossom,
    onTertiary = OnCoralBlossomContainer,
    tertiaryContainer = Color(0xFF5B1B27),
    onTertiaryContainer = CoralBlossomContainer,
    background = DarkResinBackground,
    onBackground = DarkSandstoneText,
    surface = DarkResinSurface,
    onSurface = DarkSandstoneText,
    surfaceVariant = DarkResinSurfaceVariant,
    onSurfaceVariant = Color(0xFFAEBDC0),
    outline = Color(0xFF334347),
    outlineVariant = Color(0xFF28363A)
)

val ResinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ResinCraftTheme(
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
        shapes = ResinShapes,
        content = content
    )
}
