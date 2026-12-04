package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = NavyObsidian,
    primaryContainer = CyanSoftContainer,
    onPrimaryContainer = CyanElectric,
    secondary = EmeraldMint,
    onSecondary = NavyObsidian,
    secondaryContainer = EmeraldSoftContainer,
    onSecondaryContainer = EmeraldMint,
    tertiary = ProGold,
    onTertiary = NavyObsidian,
    tertiaryContainer = ProGoldContainer,
    onTertiaryContainer = ProGold,
    background = NavyObsidian,
    onBackground = TextPrimaryDark,
    surface = NavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = NavyOutline,
    error = DangerCoral,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanLightContainer,
    onPrimaryContainer = CyanDeep,
    secondary = EmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = EmeraldLightContainer,
    onSecondaryContainer = EmeraldDeep,
    tertiary = ProGoldDark,
    onTertiary = Color.White,
    tertiaryContainer = ProGoldLightContainer,
    onTertiaryContainer = Color(0xFF5D4200),
    background = AlabasterBg,
    onBackground = TextPrimaryLight,
    surface = AlabasterSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = AlabasterSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = AlabasterOutline,
    error = DangerCoral,
    onError = Color.White
)

val OneFindClearShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun OneFindClearTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OneFindClearTypography,
        shapes = OneFindClearShapes,
        content = content
    )
}
