package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LumigramDarkColors = darkColorScheme(
    primary = DarkRosePrimary,
    onPrimary = DarkRoseOnPrimary,
    primaryContainer = DarkRosePrimaryContainer,
    onPrimaryContainer = DarkRoseOnPrimaryContainer,
    secondary = DarkPlumSecondary,
    onSecondary = DarkPlumOnSecondary,
    secondaryContainer = DarkPlumSecondaryContainer,
    onSecondaryContainer = DarkPlumOnSecondaryContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberTertiaryContainer,
    onTertiaryContainer = DarkAmberOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LumigramLightColors = lightColorScheme(
    primary = RosePrimary,
    onPrimary = RoseOnPrimary,
    primaryContainer = RosePrimaryContainer,
    onPrimaryContainer = RoseOnPrimaryContainer,
    secondary = PlumSecondary,
    onSecondary = PlumOnSecondary,
    secondaryContainer = PlumSecondaryContainer,
    onSecondaryContainer = PlumOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

val LumigramShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class LumigramExtras(
    val storyRingBrush: Brush,
    val likeColor: Color,
    val verifiedColor: Color,
    val authBackdrop: Color
)

val LocalLumigramExtras = staticCompositionLocalOf {
    LumigramExtras(
        storyRingBrush = Brush.linearGradient(
            colors = listOf(StoryAmber, StoryCoral, StoryMagenta, StoryPlum)
        ),
        likeColor = LikeRed,
        verifiedColor = VerifiedBlue,
        authBackdrop = AuthBackdropDark
    )
}

@Composable
fun LumigramTheme(
    darkModeSetting: String = "system",
    content: @Composable () -> Unit
) {
    val isDark = when (darkModeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) LumigramDarkColors else LumigramLightColors
    val extras = LumigramExtras(
        storyRingBrush = Brush.linearGradient(
            colors = listOf(StoryAmber, StoryCoral, StoryMagenta, StoryPlum)
        ),
        likeColor = LikeRed,
        verifiedColor = VerifiedBlue,
        authBackdrop = AuthBackdropDark
    )
    CompositionLocalProvider(LocalLumigramExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LumigramTypography,
            shapes = LumigramShapes,
            content = content
        )
    }
}
