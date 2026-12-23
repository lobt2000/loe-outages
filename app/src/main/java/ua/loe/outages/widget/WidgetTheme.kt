package ua.loe.outages.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.material3.ColorProviders
import androidx.glance.unit.ColorProvider
import ua.loe.outages.ui.theme.DarkStatusColors
import ua.loe.outages.ui.theme.LightStatusColors
import ua.loe.outages.ui.theme.LoeDarkColors
import ua.loe.outages.ui.theme.LoeLightColors
import ua.loe.outages.ui.theme.StatusColors
import androidx.glance.color.ColorProvider as DayNightColorProvider

/** Widgets use the exact same palette as the app (no copies of hex values here). */
object WidgetTheme {

    fun colorProviders(widgetTheme: String) = when (widgetTheme) {
        "light" -> ColorProviders(LoeLightColors)
        "dark" -> ColorProviders(LoeDarkColors)
        else -> ColorProviders(light = LoeLightColors, dark = LoeDarkColors)
    }

    fun isDark(context: Context, widgetTheme: String): Boolean = when (widgetTheme) {
        "light" -> false
        "dark" -> true
        else -> {
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            night == Configuration.UI_MODE_NIGHT_YES
        }
    }

    /** Power on/off/warning text colours that follow the widget theme setting. */
    fun statusProviders(widgetTheme: String): StatusProviders {
        fun pick(sel: (StatusColors) -> Color): ColorProvider = when (widgetTheme) {
            "light" -> ColorProvider(sel(LightStatusColors))
            "dark" -> ColorProvider(sel(DarkStatusColors))
            else -> DayNightColorProvider(day = sel(LightStatusColors), night = sel(DarkStatusColors))
        }
        return StatusProviders(
            powerOn = pick { it.powerOn },
            powerOff = pick { it.powerOff },
            warning = pick { it.warning },
        )
    }

    data class StatusProviders(
        val powerOn: ColorProvider,
        val powerOff: ColorProvider,
        val warning: ColorProvider,
    )

    /** Bitmaps can't follow day/night themselves, so the caller resolves `dark` first. */
    fun timelineColors(dark: Boolean): TimelinePalette {
        val s = if (dark) DarkStatusColors else LightStatusColors
        return TimelinePalette(
            on = s.timelineOn.toArgb(),
            off = s.timelineOff.toArgb(),
            now = s.nowMarker.toArgb(),
            label = s.powerOff.toArgb(),
        )
    }

    data class TimelinePalette(
        val on: Int,
        val off: Int,
        val now: Int,
        val label: Int,
    )
}
