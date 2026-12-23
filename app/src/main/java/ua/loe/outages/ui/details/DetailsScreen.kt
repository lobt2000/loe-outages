package ua.loe.outages.ui.details

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.domain.formatMinuteOfDay
import ua.loe.outages.domain.startMinutes
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.components.headline
import ua.loe.outages.ui.components.rememberKyivNow
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
import ua.loe.outages.ui.theme.TimelineOn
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
            TopAppBar(
                title = { Text(addr?.label ?: stringResource(R.string.address_fallback_title)) },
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
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = OutageRed)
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.address_street_building, addr.streetName, addr.buildingName))
            Text(stringResource(R.string.group_label, addr.group ?: "—"), color = MaterialTheme.colorScheme.secondary)
            Text(
                headline(power),
                color = if (power is PowerNow.OffUntil) OutageRed else PrimaryGreen,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )

            DaySection(stringResource(R.string.today), schedToday, addr.group, now, stringResource(R.string.no_data_today))
            if (schedTomorrow != null) {
                // The "now" marker is meaningless for tomorrow; park it at midnight.
                DaySection(stringResource(R.string.tomorrow), schedTomorrow, addr.group, LocalTime.MIDNIGHT, null)
            }
            stats?.let { WeekStatsSection(it) }

            TextButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://poweron.loe.lviv.ua/")))
                },
                modifier = Modifier.padding(top = 16.dp),
            ) { Text(stringResource(R.string.open_website)) }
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
                }) { Text(stringResource(R.string.action_delete), color = OutageRed) }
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
private fun DaySection(
    title: String,
    schedule: DaySchedule?,
    group: String?,
    now: LocalTime,
    missingText: String?,
) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
    val status = schedule?.statusOf(group)
    when {
        schedule == null -> missingText?.let { Text(it, color = OutageRed) }
        status is GroupStatus.Unknown -> Text(stringResource(R.string.schedule_unparsed), color = OutageRed)
        else -> {
            DayTimeline(status, now = now)
            IntervalList(status)
            schedule.updatedAt?.let {
                Text(
                    stringResource(R.string.as_of, it.format(updatedAtFmt)),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun IntervalList(status: GroupStatus?) {
    when (status) {
        is GroupStatus.PowerOn -> Text(stringResource(R.string.power_on_all_day))
        is GroupStatus.Outages -> status.intervals.forEach { iv ->
            Text(stringResource(R.string.outage_from_to, formatMinuteOfDay(iv.startMinutes), formatMinuteOfDay(iv.endMinutes)))
        }
        is GroupStatus.Unknown -> Text(status.rawText, color = OutageRed)
        null -> Text(stringResource(R.string.no_data))
    }
}

/** Seven bars (hours without power per day) plus total and average. */
@Composable
private fun WeekStatsSection(stats: PeriodStats) {
    Text(
        stringResource(R.string.stats_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 20.dp),
    )
    if (stats.knownDays == 0) {
        Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodySmall)
        return
    }
    val locale = Locale.getDefault()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        stats.days.forEach { day ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    day.minutesOff?.let { formatHours(it) } ?: "—",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    drawRoundRect(TimelineOn, size = size, cornerRadius = CornerRadius(6f, 6f))
                    val frac = (day.minutesOff ?: 0) / 1440f
                    val h = size.height * frac
                    drawRoundRect(
                        OutageRed,
                        topLeft = Offset(0f, size.height - h),
                        size = Size(size.width, h),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
                Text(
                    day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelSmall,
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
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** Hours with one decimal when needed: 4, 4.5. */
private fun formatHours(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}" else "%.1f".format(minutes / 60f)
