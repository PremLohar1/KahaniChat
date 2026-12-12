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
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SaffronPrimaryLight,
    onPrimary = OnSaffronPrimaryLight,
    primaryContainer = SaffronContainerLight,
    onPrimaryContainer = OnSaffronContainerLight,
    secondary = PlumSecondaryLight,
    onSecondary = OnPlumSecondaryLight,
    secondaryContainer = PlumContainerLight,
    onSecondaryContainer = OnPlumContainerLight,
    tertiary = TealTertiaryLight,
    onTertiary = OnTealTertiaryLight,
    tertiaryContainer = TealContainerLight,
    onTertiaryContainer = OnTealContainerLight,
    background = IvoryBackground,
    onBackground = InkOnSurfaceLight,
    surface = IvorySurface,
    onSurface = InkOnSurfaceLight,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkMutedLight,
    outline = OutlineLight,
    error = ErrorCrimson,
)

private val DarkColorScheme = darkColorScheme(
    primary = ObsidianPrimaryDark,
    onPrimary = OnObsidianPrimaryDark,
    primaryContainer = ObsidianContainerDark,
    onPrimaryContainer = OnObsidianContainerDark,
    secondary = PlumSecondaryDark,
    onSecondary = OnPlumSecondaryDark,
    secondaryContainer = PlumContainerDark,
    onSecondaryContainer = OnPlumContainerDark,
    tertiary = TealTertiaryDark,
    onTertiary = OnTealTertiaryDark,
    tertiaryContainer = TealContainerDark,
    onTertiaryContainer = OnTealContainerDark,
    background = ObsidianBackground,
    onBackground = WhiteOnSurfaceDark,
    surface = ObsidianSurface,
    onSurface = WhiteOnSurfaceDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = SlateMutedDark,
    outline = OutlineDark,
    error = ErrorCrimson,
)

private val KahaaniShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalKahaaniColors = staticCompositionLocalOf { DarkExtendedColors }

object KahaaniTheme {
    val colors: KahaaniExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKahaaniColors.current
}

@Composable
fun KahaaniChatTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "light" -> false
        "dark" -> true
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalKahaaniColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KahaaniTypography,
            shapes = KahaaniShapes,
            content = content,
        )
    }
}
