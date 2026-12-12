package ua.loe.outages.ui.addresses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
import ua.loe.outages.widget.OutageWidget
import ua.loe.outages.work.OutageReminderScheduler
import ua.loe.outages.work.RefreshWorker
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressesScreen(
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val store = LoeApp.instance.dataStore
    val cache by store.cacheFlow.collectAsState(initial = AppCache())
    val kyiv = ZoneId.of("Europe/Kyiv")
    val repo = remember { ScheduleRepository(store = store) }
    val addressRepo = remember { AddressRepository(store = store) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingDelete by remember { mutableStateOf<SavedAddress?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Мої адреси") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(onClick = {
                        RefreshWorker.enqueueNow(LoeApp.instance)
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Налаштування")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                containerColor = PrimaryGreen,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Додати адресу")
            }
        },
    ) { padding ->
        val data = cache
        val addresses = data.addresses
        val today = repo.scheduleForDate(data, LocalDate.now(kyiv))
        if (addresses.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Додайте адресу, щоб бачити графік ГПВ", style = MaterialTheme.typography.bodyLarge)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            data.lastError?.let { err ->
                item {
                    Text("Помилка оновлення: $err", color = OutageRed, style = MaterialTheme.typography.bodySmall)
                }
            }
            itemsIndexed(addresses, key = { _, a -> a.id }) { index, addr ->
                AddressCard(
                    addr = addr,
                    status = today?.groups?.get(addr.group),
                    canMoveUp = index > 0,
                    canMoveDown = index < addresses.lastIndex,
                    onOpen = onOpen,
                    onDelete = { pendingDelete = addr },
                    onMoveUp = {
                        scope.launch {
                            val list = addresses.toMutableList()
                            val i = list.indexOfFirst { it.id == addr.id }
                            if (i > 0) {
                                val tmp = list[i - 1]
                                list[i - 1] = list[i]
                                list[i] = tmp
                                addressRepo.updateAddresses(list)
                                OutageWidget().updateAll(context)
                            }
                        }
                    },
                    onMoveDown = {
                        scope.launch {
                            val list = addresses.toMutableList()
                            val i = list.indexOfFirst { it.id == addr.id }
                            if (i in 0 until list.lastIndex) {
                                val tmp = list[i + 1]
                                list[i + 1] = list[i]
                                list[i] = tmp
                                addressRepo.updateAddresses(list)
                                OutageWidget().updateAll(context)
                            }
                        }
                    },
                )
            }
        }
    }

    pendingDelete?.let { addr ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Видалити адресу?") },
            text = { Text(addr.label) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            addressRepo.deleteAddress(addr.id)
                            OutageWidget().updateAll(context)
                            OutageReminderScheduler.rescheduleAll(context)
                            pendingDelete = null
                        }
                    },
                ) { Text("Видалити", color = OutageRed) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Скасувати") }
            },
        )
    }
}

@Composable
private fun AddressCard(
    addr: SavedAddress,
    status: ua.loe.outages.data.parse.GroupStatus?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: (String) -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val now = PowerStatus.evaluate(if (addr.group == null) null else status)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .clickable { onOpen(addr.id) },
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(addr.label, style = MaterialTheme.typography.titleMedium)
                    Text(addr.group ?: "—", color = MaterialTheme.colorScheme.secondary)
                }
                Text(
                    "вул. ${addr.streetName}, ${addr.buildingName}, ${addr.cityName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Вище")
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Нижче")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Видалити", tint = OutageRed)
            }
        }
        Column(Modifier.clickable { onOpen(addr.id) }) {
            if (addr.group != null) {
                DayTimeline(status = status, modifier = Modifier.padding(top = 8.dp))
            }
            Text(
                PowerStatus.statusHeadline(now),
                style = MaterialTheme.typography.bodyMedium,
                color = when (now) {
                    is ua.loe.outages.domain.PowerNow.OffUntil -> OutageRed
                    else -> PrimaryGreen
                },
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
