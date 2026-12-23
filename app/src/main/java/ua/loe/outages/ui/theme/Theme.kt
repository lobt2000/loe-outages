package ua.loe.outages.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Full schemes: every role is set so no Material baseline (purple) colour leaks in. */
val LoeLightColors: ColorScheme = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3F7),
    onPrimaryContainer = Color(0xFF0B1F36),
    inversePrimary = NavyLight,
    secondary = Color(0xFF4A5F78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE5F0),
    onSecondaryContainer = Color(0xFF16263A),
    tertiary = AmberDeep,
    onTertiary = Color.White,
    tertiaryContainer = Amber,
    onTertiaryContainer = OnAmber,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = LightSurface,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = Navy,
    inverseSurface = Color(0xFF2B3139),
    inverseOnSurface = Color(0xFFEDF1F6),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = Color.Black,
    surfaceBright = LightSurface,
    surfaceDim = Color(0xFFD7DDE5),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F4F8),
    surfaceContainer = Color(0xFFEBEFF4),
    surfaceContainerHigh = Color(0xFFE5EAF0),
    surfaceContainerHighest = Color(0xFFDFE5EC),
)

val LoeDarkColors: ColorScheme = darkColorScheme(
    primary = NavyLight,
    onPrimary = Color(0xFF0B2A4A),
    primaryContainer = Navy,
    onPrimaryContainer = Color(0xFFD6E3F7),
    inversePrimary = Navy,
    secondary = Color(0xFFB4C8E0),
    onSecondary = Color(0xFF1E3248),
    secondaryContainer = Color(0xFF33475F),
    onSecondaryContainer = Color(0xFFDCE5F0),
    tertiary = AmberBright,
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Amber,
    onTertiaryContainer = OnAmber,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = NavyLight,
    inverseSurface = DarkOnSurface,
    inverseOnSurface = Color(0xFF2B3139),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = Color.Black,
    surfaceBright = Color(0xFF353C47),
    surfaceDim = DarkSurface,
    surfaceContainerLowest = Color(0xFF0A0F15),
    surfaceContainerLow = Color(0xFF151B23),
    surfaceContainer = DarkContainer,
    surfaceContainerHigh = Color(0xFF222A35),
    surfaceContainerHighest = Color(0xFF2C3440),
)

/** Semantic colours that Material has no slot for. Shared by the app and the widgets. */
@Immutable
data class StatusColors(
    val powerOn: Color,
    val powerOnContainer: Color,
    val onPowerOnContainer: Color,
    val powerOff: Color,
    val powerOffContainer: Color,
    val onPowerOffContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    /** Timeline background: hours with power. */
    val timelineOn: Color,
    /** Timeline bars: hours without power. */
    val timelineOff: Color,
    val nowMarker: Color,
    val appBar: Color,
    val onAppBar: Color,
)

val LightStatusColors = StatusColors(
    powerOn = PowerOnLight,
    powerOnContainer = Color(0xFFD3F2E0),
    onPowerOnContainer = Color(0xFF0A3D24),
    powerOff = PowerOffLight,
    powerOffContainer = Color(0xFFFFDAD6),
    onPowerOffContainer = Color(0xFF5C0A0A),
    warning = WarningLight,
    warningContainer = Color(0xFFFFE8BF),
    onWarningContainer = Color(0xFF3D2800),
    timelineOn = Color(0xFFBFE3CD),
    timelineOff = Color(0xFFD93A3A),
    nowMarker = Navy,
    appBar = Navy,
    onAppBar = Color.White,
)

val DarkStatusColors = StatusColors(
    powerOn = PowerOnDark,
    powerOnContainer = Color(0xFF12432A),
    onPowerOnContainer = Color(0xFFB8F2CF),
    powerOff = PowerOffDark,
    powerOffContainer = Color(0xFF6B1414),
    onPowerOffContainer = Color(0xFFFFDAD6),
    warning = WarningDark,
    warningContainer = Color(0xFF4A3300),
    onWarningContainer = Color(0xFFFFE8BF),
    timelineOn = Color(0xFF1F4A33),
    timelineOff = Color(0xFFE5534B),
    nowMarker = AmberBright,
    appBar = DarkContainer,
    onAppBar = DarkOnSurface,
)

private val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

object LoeColors {
    val status: StatusColors
        @Composable @ReadOnlyComposable
        get() = LocalStatusColors.current
}

@Composable
fun LoeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Wallpaper-based colours (Android 12+). Off by default so the brand palette is used. */
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LoeDarkColors
        else -> LoeLightColors
    }
    // Status colours stay fixed even with dynamic colour: green/red must keep their meaning.
    val status = if (darkTheme) DarkStatusColors else LightStatusColors
    CompositionLocalProvider(LocalStatusColors provides status) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
