package ua.loe.outages.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,
    secondary = SecondaryBlue,
    onSecondary = Color.White,
    tertiary = OutageOrange,
    error = OutageRed,
    background = SurfaceTint,
    surface = Color.White,
    onBackground = Color(0xFF1A2420),
    onSurface = Color(0xFF1A2420),
)

private val DarkColors = darkColorScheme(
    primary = PrimaryGreenDark,
    onPrimary = Color(0xFF003822),
    secondary = SecondaryBlueDark,
    onSecondary = Color(0xFF00324A),
    tertiary = OutageOrangeDark,
    error = OutageRedDark,
    background = SurfaceTintDark,
    surface = Color(0xFF1A2420),
    onBackground = Color(0xFFE8F0EC),
    onSurface = Color(0xFFE8F0EC),
)

@Composable
fun LoeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
