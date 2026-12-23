package ua.loe.outages.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import ua.loe.outages.domain.KyivTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Current Kyiv time truncated to the minute; recomposes callers at each minute boundary. */
@Composable
fun rememberKyivNow(): LocalTime {
    val now by produceState(KyivTime.now().truncatedTo(ChronoUnit.MINUTES)) {
        while (true) {
            val t = KyivTime.now()
            value = t.truncatedTo(ChronoUnit.MINUTES)
            delay(60_000L - (t.second * 1_000L + t.nano / 1_000_000L))
        }
    }
    return now
}
