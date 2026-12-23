package ua.loe.outages.ui.details

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.PowerOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.loe.outages.R
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PeriodStats
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.domain.formatMinuteOfDay
import ua.loe.outages.domain.startMinutes
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.components.LoeTopBar
import ua.loe.outages.ui.components.PowerStatusPill
import ua.loe.outages.ui.components.rememberKyivNow
import ua.loe.outages.ui.theme.LoeColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val updatedAtFmt = DateTimeFormatter.ofPattern("HH:mm dd.MM.yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    addressId: String,
    onBack: () -> Unit,
    vm: DetailsViewModel = viewModel(),
) {
    val cache by vm.cache.collectAsStateWithLifecycle()
    val addr = cache?.addresses?.find { it.id == addressId }
    val context = LocalContext.current
    val now = rememberKyivNow()
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LoeTopBar(
                title = addr?.label ?: stringResource(R.string.address_fallback_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (addr != null) {
                        IconButton(onClick = { renaming = true }) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_rename))
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        val data = cache
        if (addr == null || data == null) {
            Text(stringResource(R.string.address_not_found), Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        val todayDate = remember(now) { KyivTime.today() }
        val days = remember(data) { vm.schedulesByDate(data) }
        val schedToday = days[todayDate]
        val schedTomorrow = days[todayDate.plusDays(1)]
        val power = PowerStatus.evaluate(schedToday?.statusOf(addr.group), now)
        val stats = remember(data, addr.group, todayDate) {
            addr.group?.let { vm.weekStats(data, it, todayDate) }
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                Text(
                    stringResource(R.string.address_street_building, addr.streetName, addr.buildingName),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.group_label, addr.group ?: "—"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PowerStatusPill(power, large = true, modifier = Modifier.padding(top = 12.dp))
            }

            DaySection(stringResource(R.string.today), schedToday, addr.group, now, stringResource(R.string.no_data_today))
            if (schedTomorrow != null) {
                // The "now" marker is meaningless for tomorrow.
                DaySection(stringResource(R.string.tomorrow), schedTomorrow, addr.group, null, null)
            }
            stats?.let { WeekStatsSection(it) }

            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://poweron.loe.lviv.ua/")))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.open_website))
            }
        }
    }

    if (confirmDelete && addr != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_address_question)) },
            text = { Text(addr.label) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(addr.id, onBack)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (renaming && addr != null) {
        var label by remember { mutableStateOf(addr.label) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.address_label_title)) },
            text = { OutlinedTextField(value = label, onValueChange = { label = it }, singleLine = true) },
            confirmButton = {
                TextButton(
                    enabled = label.isNotBlank(),
                    onClick = {
                        vm.rename(addr.id, label.trim())
                        renaming = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun SectionCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
            }
            content()
        }
    }
}

@Composable
private fun DaySection(
    title: String,
    schedule: DaySchedule?,
    group: String?,
    now: LocalTime?,
    missingText: String?,
) {
    val c = LoeColors.status
    SectionCard(title) {
        val status = schedule?.statusOf(group)
        when {
            schedule == null -> missingText?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            status is GroupStatus.Unknown -> Text(stringResource(R.string.schedule_unparsed), color = c.warning)
            else -> {
                DayTimeline(status, now = now)
                Spacer(Modifier.height(8.dp))
                IntervalList(status)
                schedule.updatedAt?.let {
                    Text(
                        stringResource(R.string.as_of, it.format(updatedAtFmt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IntervalList(status: GroupStatus?) {
    val c = LoeColors.status
    when (status) {
        is GroupStatus.PowerOn -> Text(stringResource(R.string.power_on_all_day), color = c.powerOn)
        is GroupStatus.Outages -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            status.intervals.forEach { iv ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PowerOff, contentDescription = null, tint = c.powerOff, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.outage_from_to, formatMinuteOfDay(iv.startMinutes), formatMinuteOfDay(iv.endMinutes)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        is GroupStatus.Unknown -> Text(status.rawText, color = c.warning)
        null -> Text(stringResource(R.string.no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Seven bars (hours without power per day) plus total and average. */
@Composable
private fun WeekStatsSection(stats: PeriodStats) {
    val c = LoeColors.status
    SectionCard(stringResource(R.string.stats_title)) {
        if (stats.knownDays == 0) {
            Text(
                stringResource(R.string.stats_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val locale = Locale.getDefault()
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stats.days.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        day.minutesOff?.let { formatHours(it) } ?: "—",
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                    Canvas(
                        Modifier
                            .padding(vertical = 4.dp)
                            .fillMaxWidth()
                            .height(64.dp),
                    ) {
                        val r = CornerRadius(6.dp.toPx())
                        drawRoundRect(c.timelineOn, size = size, cornerRadius = r)
                        val h = size.height * ((day.minutesOff ?: 0) / 1440f)
                        drawRoundRect(c.timelineOff, topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = r)
                    }
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            stringResource(
                R.string.stats_summary,
                formatHours(stats.totalMinutesOff),
                formatHours(stats.averageMinutesOff),
                stats.knownDays,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Hours with one decimal when needed: 4, 4.5. */
private fun formatHours(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}" else "%.1f".format(minutes / 60f)
