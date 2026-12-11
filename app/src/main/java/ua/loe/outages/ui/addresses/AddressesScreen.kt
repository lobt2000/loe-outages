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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.loe.outages.LoeApp
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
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
            items(addresses, key = { it.id }) { addr ->
                AddressCard(addr, today?.groups?.get(addr.group), onOpen)
            }
        }
    }
}

@Composable
private fun AddressCard(
    addr: SavedAddress,
    status: ua.loe.outages.data.parse.GroupStatus?,
    onOpen: (String) -> Unit,
) {
    val now = PowerStatus.evaluate(if (addr.group == null) null else status)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(addr.id) }
            .padding(vertical = 4.dp),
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
