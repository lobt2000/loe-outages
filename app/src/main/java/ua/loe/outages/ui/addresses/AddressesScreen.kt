package ua.loe.outages.ui.addresses

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.loe.outages.R
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.components.headline
import ua.loe.outages.ui.components.rememberKyivNow
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.PrimaryGreen
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressesScreen(
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    vm: AddressesViewModel = viewModel(),
) {
    val cache = vm.cache.collectAsStateWithLifecycle().value ?: AppCache()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val now = rememberKyivNow()
    var pendingDelete by remember { mutableStateOf<SavedAddress?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.addresses_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(onClick = vm::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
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
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_address_title))
            }
        },
    ) { padding ->
        val addresses = cache.addresses
        // `now` is a key so the date rolls over at midnight too.
        val todayDate = remember(now) { KyivTime.today() }
        val today = remember(cache, todayDate) { vm.scheduleFor(cache, todayDate) }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (addresses.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.addresses_empty), style = MaterialTheme.typography.bodyLarge)
                }
                return@PullToRefreshBox
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "status") { FreshnessLine(cache, now) }
                itemsIndexed(addresses, key = { _, a -> a.id }) { index, addr ->
                    AddressCard(
                        addr = addr,
                        status = today?.statusOf(addr.group),
                        now = now,
                        canMoveUp = index > 0,
                        canMoveDown = index < addresses.lastIndex,
                        onOpen = onOpen,
                        onDelete = { pendingDelete = addr },
                        onMoveUp = { vm.move(addr.id, -1) },
                        onMoveDown = { vm.move(addr.id, +1) },
                    )
                }
            }
        }
    }

    pendingDelete?.let { addr ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_address_question)) },
            text = { Text(addr.label) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(addr.id)
                    pendingDelete = null
                }) { Text(stringResource(R.string.action_delete), color = OutageRed) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** "Updated 5 min ago", turning into a warning when data is older than two refresh intervals. */
@Composable
private fun FreshnessLine(cache: AppCache, now: LocalTime) {
    val nowMs = remember(now) { System.currentTimeMillis() }
    val last = cache.lastSuccessEpochMs
    val stale = last == 0L || nowMs - last > 2L * cache.refreshIntervalMinutes * 60_000
    Column {
        if (last > 0L) {
            val ago = DateUtils.getRelativeTimeSpanString(last, nowMs, DateUtils.MINUTE_IN_MILLIS).toString()
            Text(
                stringResource(R.string.updated_ago, ago),
                style = MaterialTheme.typography.bodySmall,
                color = if (stale) OutageRed else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (stale) {
            Text(stringResource(R.string.data_may_be_stale), color = OutageRed, style = MaterialTheme.typography.bodySmall)
        }
        cache.lastError?.let {
            Text(stringResource(R.string.refresh_error, it), color = OutageRed, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AddressCard(
    addr: SavedAddress,
    status: GroupStatus?,
    now: LocalTime,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: (String) -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val power = PowerStatus.evaluate(status, now)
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
                    stringResource(R.string.address_full, addr.streetName, addr.buildingName, addr.cityName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.action_move_up))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.action_move_down))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = OutageRed)
            }
        }
        Column(Modifier.clickable { onOpen(addr.id) }) {
            if (addr.group != null) {
                DayTimeline(status = status, now = now, modifier = Modifier.padding(top = 8.dp))
            }
            Text(
                headline(power),
                style = MaterialTheme.typography.bodyMedium,
                color = if (power is PowerNow.OffUntil) OutageRed else PrimaryGreen,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
