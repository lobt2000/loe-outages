package ua.loe.outages.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.material3.ColorProviders
import ua.loe.outages.ui.theme.OutageOrange
import ua.loe.outages.ui.theme.OutageOrangeDark
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.OutageRedDark
import ua.loe.outages.ui.theme.PrimaryGreen
import ua.loe.outages.ui.theme.PrimaryGreenDark
import ua.loe.outages.ui.theme.SecondaryBlue
import ua.loe.outages.ui.theme.SecondaryBlueDark
import ua.loe.outages.ui.theme.SurfaceTint
import ua.loe.outages.ui.theme.SurfaceTintDark
import ua.loe.outages.ui.theme.TimelineOn
import ua.loe.outages.ui.theme.TimelineOnDark

object WidgetTheme {

    private val LightScheme = lightColorScheme(
        primary = PrimaryGreen,
        onPrimary = Color.White,
        secondary = SecondaryBlue,
        onSecondary = Color.White,
        tertiary = OutageOrange,
        error = OutageRed,
        onError = Color.White,
        background = SurfaceTint,
        onBackground = Color(0xFF1A2420),
        surface = Color.White,
        onSurface = Color(0xFF1A2420),
        surfaceVariant = Color(0xFFE4EEE8),
        onSurfaceVariant = Color(0xFF6C7A73),
        outline = Color(0xFFB0BEB6),
    )

    private val DarkScheme = darkColorScheme(
        primary = PrimaryGreenDark,
        onPrimary = Color(0xFF003822),
        secondary = SecondaryBlueDark,
        onSecondary = Color(0xFF00324A),
        tertiary = OutageOrangeDark,
        error = OutageRedDark,
        onError = Color(0xFF3B0A08),
        background = SurfaceTintDark,
        onBackground = Color(0xFFE8F0EC),
        surface = Color(0xFF1A2420),
        onSurface = Color(0xFFE8F0EC),
        surfaceVariant = Color(0xFF2A3B34),
        onSurfaceVariant = Color(0xFFA8B5AE),
        outline = Color(0xFF5A6B63),
    )

    fun colorProviders(widgetTheme: String) = when (widgetTheme) {
        "light" -> ColorProviders(LightScheme)
        "dark" -> ColorProviders(DarkScheme)
        else -> ColorProviders(light = LightScheme, dark = DarkScheme)
    }

    fun isDark(context: Context, widgetTheme: String): Boolean = when (widgetTheme) {
        "light" -> false
        "dark" -> true
        else -> {
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            night == Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun timelineColors(dark: Boolean) = if (dark) {
        TimelinePalette(
            on = TimelineOnDark.toArgb(),
            off = OutageRedDark.copy(alpha = 0.90f).toArgb(),
            now = SecondaryBlueDark.toArgb(),
            label = OutageRedDark.toArgb(),
        )
    } else {
        TimelinePalette(
            on = TimelineOn.toArgb(),
            off = OutageRed.copy(alpha = 0.90f).toArgb(),
            now = SecondaryBlue.toArgb(),
            label = OutageRed.toArgb(),
        )
    }

    data class TimelinePalette(
        val on: Int,
        val off: Int,
        val now: Int,
        val label: Int,
    )
}
