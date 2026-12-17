package org.cyphr.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class CyphrColors(
    val canvas: Color,
    val card: Color,
    val nested: Color,
    val border: Color,
    val ink: Color,
    val muted: Color,
    val heroBg: Color,
    val heroFg: Color,
    val heroMuted: Color,
    val verifiedBg: Color,
    val verifiedFg: Color,
    val warningBg: Color,
    val warningFg: Color,
    val dangerBg: Color,
    val dangerFg: Color
)

private val LightCyphrColors = CyphrColors(
    canvas = LightCanvas,
    card = LightCardSurface,
    nested = LightNestedSurface,
    border = LightCardBorder,
    ink = LightInk,
    muted = LightMuted,
    heroBg = LightHeroBg,
    heroFg = LightHeroFg,
    heroMuted = LightHeroMuted,
    verifiedBg = StatusVerifiedBgLight,
    verifiedFg = StatusVerifiedFgLight,
    warningBg = StatusWarningBgLight,
    warningFg = StatusWarningFgLight,
    dangerBg = StatusDangerBgLight,
    dangerFg = StatusDangerFgLight
)

private val DarkCyphrColors = CyphrColors(
    canvas = DarkCanvas,
    card = DarkCardSurface,
    nested = DarkNestedSurface,
    border = DarkCardBorder,
    ink = DarkInk,
    muted = DarkMuted,
    heroBg = DarkHeroBg,
    heroFg = DarkHeroFg,
    heroMuted = DarkHeroMuted,
    verifiedBg = StatusVerifiedBgDark,
    verifiedFg = StatusVerifiedFgDark,
    warningBg = StatusWarningBgDark,
    warningFg = StatusWarningFgDark,
    dangerBg = StatusDangerBgDark,
    dangerFg = StatusDangerFgDark
)

val LocalCyphrColors = staticCompositionLocalOf { LightCyphrColors }

val CyphrTokens: CyphrColors
    @Composable get() = LocalCyphrColors.current

private val DarkColorScheme = darkColorScheme(
    primary = DarkInk,
    onPrimary = LightInk,
    primaryContainer = DarkNestedSurface,
    onPrimaryContainer = DarkInk,
    secondary = DarkMuted,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkNestedSurface,
    onSecondaryContainer = DarkInk,
    tertiary = DarkMuted,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkCanvas,
    onSurface = DarkInk,
    surfaceVariant = DarkNestedSurface,
    onSurfaceVariant = DarkMuted,
    surfaceContainer = DarkCardSurface,
    outline = DarkCardBorder,
    outlineVariant = DarkCardBorder,
    error = ErrorDark,
    errorContainer = StatusDangerBgDark,
    onErrorContainer = StatusDangerFgDark
)

private val LightColorScheme = lightColorScheme(
    primary = LightInk,
    onPrimary = Color.White,
    primaryContainer = LightNestedSurface,
    onPrimaryContainer = LightInk,
    secondary = LightMuted,
    onSecondary = Color.White,
    secondaryContainer = LightNestedSurface,
    onSecondaryContainer = LightInk,
    tertiary = LightMuted,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightCanvas,
    onSurface = LightInk,
    surfaceVariant = LightNestedSurface,
    onSurfaceVariant = LightMuted,
    surfaceContainer = LightCardSurface,
    outline = LightCardBorder,
    outlineVariant = LightCardBorder,
    error = ErrorLight,
    errorContainer = StatusDangerBgLight,
    onErrorContainer = StatusDangerFgLight
)

@Composable
fun CyphrTheme(
    forceDarkTheme: Boolean? = null,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (forceDarkTheme) {
        true -> true
        false -> false
        null -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val cyphrColors = if (darkTheme) DarkCyphrColors else LightCyphrColors

    CompositionLocalProvider(LocalCyphrColors provides cyphrColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
