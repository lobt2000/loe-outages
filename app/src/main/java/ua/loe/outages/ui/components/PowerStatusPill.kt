package ua.loe.outages.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.PowerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.ui.theme.LoeColors

private data class PillStyle(val icon: ImageVector, val container: Color, val content: Color)

/** The main answer of the app: is there power right now, and until when. Icon + colour + text. */
@Composable
fun PowerStatusPill(power: PowerNow, modifier: Modifier = Modifier, large: Boolean = false) {
    val c = LoeColors.status
    val style = when (power) {
        is PowerNow.OffUntil -> PillStyle(Icons.Outlined.PowerOff, c.powerOffContainer, c.onPowerOffContainer)
        is PowerNow.OnUntil, PowerNow.AllDayOn -> PillStyle(Icons.Outlined.Bolt, c.powerOnContainer, c.onPowerOnContainer)
        is PowerNow.Unknown, PowerNow.NotInSchedule ->
            PillStyle(Icons.AutoMirrored.Outlined.HelpOutline, c.warningContainer, c.onWarningContainer)
    }
    Row(
        modifier
            .background(style.container, RoundedCornerShape(50))
            .padding(horizontal = if (large) 16.dp else 12.dp, vertical = if (large) 10.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Decorative: the text carries the meaning for screen readers.
        Icon(style.icon, contentDescription = null, tint = style.content, modifier = Modifier.size(if (large) 22.dp else 18.dp))
        Text(
            headline(power),
            color = style.content,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
