package ua.loe.outages.ui.details

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.domain.formatMinuteOfDay
import ua.loe.outages.domain.startMinutes
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.components.rememberKyivNow
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
import ua.loe.outages.work.LocalChanges
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val updatedAtFmt = DateTimeFormatter.ofPattern("HH:mm dd.MM.yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(addressId: String, onBack: () -> Unit) {
    val store = LoeApp.instance.dataStore
    val cache by store.cacheFlow.collectAsState(initial = null)
    val repo = remember { ScheduleRepository(store = store) }
    val addressRepo = remember { AddressRepository(store = store) }
    val addr = cache?.addresses?.find { it.id == addressId }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = rememberKyivNow()
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(addr?.label ?: "Адреса") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (addr != null) {
                        IconButton(onClick = { renaming = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Перейменувати")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Видалити", tint = OutageRed)
                        }
                    }
                },
            )
        },
    ) { padding ->
        val data = cache
        if (addr == null || data == null) {
            Text("Адресу не знайдено", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        val todayDate = remember(now) { KyivTime.today() }
        val days = remember(data) { repo.schedulesByDate(data) }
        val schedToday = days[todayDate]
        val schedTomorrow = days[todayDate.plusDays(1)]
        val statusToday = schedToday?.statusOf(addr.group)
        val power = PowerStatus.evaluate(statusToday, now)

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("вул. ${addr.streetName}, ${addr.buildingName}")
            Text("Група ${addr.group ?: "—"}", color = MaterialTheme.colorScheme.secondary)
            Text(
                PowerStatus.statusHeadline(power),
                color = if (power is PowerNow.OffUntil) OutageRed else PrimaryGreen,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )

            DaySection("Сьогодні", schedToday, addr.group, now, missingText = "Немає даних на сьогодні")
            if (schedTomorrow != null) {
                // The "now" marker is meaningless for tomorrow; park it at midnight.
                DaySection("Завтра", schedTomorrow, addr.group, LocalTime.MIDNIGHT, missingText = null)
            }

            TextButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://poweron.loe.lviv.ua/")))
                },
                modifier = Modifier.padding(top = 16.dp),
            ) { Text("Відкрити сайт") }
        }
    }

    if (confirmDelete && addr != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Видалити адресу?") },
            text = { Text(addr.label) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            addressRepo.deleteAddress(addr.id)
                            LocalChanges.apply(context)
                            confirmDelete = false
                            onBack()
                        }
                    },
                ) { Text("Видалити", color = OutageRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Скасувати") }
            },
        )
    }

    if (renaming && addr != null) {
        var label by remember { mutableStateOf(addr.label) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Назва адреси") },
            text = {
                OutlinedTextField(value = label, onValueChange = { label = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    enabled = label.isNotBlank(),
                    onClick = {
                        scope.launch {
                            addressRepo.renameAddress(addr.id, label.trim())
                            LocalChanges.apply(context)
                            renaming = false
                        }
                    },
                ) { Text("Зберегти") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text("Скасувати") }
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
        status is GroupStatus.Unknown -> Text("Не вдалося розібрати графік — відкрийте сайт", color = OutageRed)
        else -> {
            DayTimeline(status, now = now)
            IntervalList(status)
            schedule.updatedAt?.let {
                Text(
                    "станом на ${it.format(updatedAtFmt)}",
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
        is GroupStatus.PowerOn -> Text("Електроенергія є.")
        is GroupStatus.Outages -> status.intervals.forEach { iv ->
            Text("Немає з ${formatMinuteOfDay(iv.startMinutes)} до ${formatMinuteOfDay(iv.endMinutes)}")
        }
        is GroupStatus.Unknown -> Text(status.rawText, color = OutageRed)
        null -> Text("Немає даних")
    }
}
