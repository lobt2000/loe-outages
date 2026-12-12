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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
import ua.loe.outages.widget.OutageWidget
import ua.loe.outages.work.OutageReminderScheduler
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(addressId: String, onBack: () -> Unit) {
    val store = LoeApp.instance.dataStore
    val cache by store.cacheFlow.collectAsState(initial = null)
    val repo = remember { ScheduleRepository(store = store) }
    val addressRepo = remember { AddressRepository(store = store) }
    val kyiv = ZoneId.of("Europe/Kyiv")
    val addr = cache?.addresses?.find { it.id == addressId }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }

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
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Видалити", tint = OutageRed)
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (addr == null || cache == null) {
            Text("Адресу не знайдено", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        val today = LocalDate.now(kyiv)
        val schedToday = repo.scheduleForDate(cache!!, today)
        val schedTomorrow = repo.scheduleForDate(cache!!, today.plusDays(1))
        val statusToday = addr.group?.let { schedToday?.groups?.get(it) }
        val statusTomorrow = addr.group?.let { schedTomorrow?.groups?.get(it) }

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
                PowerStatus.statusHeadline(PowerStatus.evaluate(if (addr.group == null) null else statusToday)),
                color = PrimaryGreen,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )

            Text("Сьогодні", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
            when {
                schedToday == null -> Text("Немає даних на сьогодні", color = OutageRed)
                statusToday is GroupStatus.Unknown -> Text("Не вдалося розібрати графік — відкрийте сайт", color = OutageRed)
                else -> {
                    DayTimeline(statusToday)
                    IntervalList(statusToday)
                    schedToday.updatedAt?.let {
                        Text(
                            "станом на ${it.format(DateTimeFormatter.ofPattern("HH:mm dd.MM.yyyy"))}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            if (schedTomorrow != null) {
                Text("Завтра", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                DayTimeline(statusTomorrow)
                IntervalList(statusTomorrow)
            }

            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://poweron.loe.lviv.ua/")),
                    )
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
                            OutageWidget().updateAll(context)
                            OutageReminderScheduler.rescheduleAll(context)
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
}

@Composable
private fun IntervalList(status: GroupStatus?) {
    when (status) {
        is GroupStatus.PowerOn -> Text("Електроенергія є.")
        is GroupStatus.Outages -> status.intervals.forEach { iv ->
            val end = if (iv.endMinutes >= 1440) "24:00" else
                "%02d:%02d".format(iv.endMinutes / 60, iv.endMinutes % 60)
            Text("Немає з ${"%02d:%02d".format(iv.start.hour, iv.start.minute)} до $end")
        }
        is GroupStatus.Unknown -> Text(status.rawText, color = OutageRed)
        null -> Text("Немає даних")
    }
}
