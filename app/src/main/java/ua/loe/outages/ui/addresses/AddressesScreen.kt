package ua.loe.outages.ui.addresses

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.loe.outages.R
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.ui.components.DayTimeline
import ua.loe.outages.ui.components.LoeTopBar
import ua.loe.outages.ui.components.PowerStatusPill
import ua.loe.outages.ui.components.rememberKyivNow
import ua.loe.outages.ui.theme.LoeColors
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
            LoeTopBar(
                title = stringResource(R.string.addresses_title),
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
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_address)) },
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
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
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.addresses_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                return@PullToRefreshBox
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Bottom padding keeps the last card clear of the FAB.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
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
                        onOpen = { onOpen(addr.id) },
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
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/**
 * "Updated 5 min ago" as a quiet chip; turns amber (warning, not outage-red) when data is older
 * than two refresh intervals, and shows the last error separately.
 */
@Composable
private fun FreshnessLine(cache: AppCache, now: LocalTime) {
    val c = LoeColors.status
    val nowMs = remember(now) { System.currentTimeMillis() }
    val last = cache.lastSuccessEpochMs
    val stale = last == 0L || nowMs - last > 2L * cache.refreshIntervalMinutes * 60_000
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (last > 0L) {
            val ago = DateUtils.getRelativeTimeSpanString(last, nowMs, DateUtils.MINUTE_IN_MILLIS).toString()
            InfoChip(
                text = stringResource(R.string.updated_ago, ago) +
                    if (stale) " · " + stringResource(R.string.data_may_be_stale) else "",
                icon = if (stale) Icons.Outlined.WarningAmber else Icons.Outlined.Schedule,
                warning = stale,
            )
        } else if (stale) {
            InfoChip(stringResource(R.string.data_may_be_stale), Icons.Outlined.WarningAmber, warning = true)
        }
        cache.lastError?.let {
            Text(
                stringResource(R.string.refresh_error, it),
                color = c.warning,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun InfoChip(text: String, icon: ImageVector, warning: Boolean) {
    val c = LoeColors.status
    val container = if (warning) c.warningContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (warning) c.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .background(container, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(text, color = content, style = MaterialTheme.typography.labelMedium, maxLines = 2)
    }
}

@Composable
private fun AddressCard(
    addr: SavedAddress,
    status: GroupStatus?,
    now: LocalTime,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val power = PowerStatus.evaluate(status, now)
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        addr.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.address_full, addr.streetName, addr.buildingName, addr.cityName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                addr.group?.let { GroupBadge(it) }
                CardMenu(canMoveUp, canMoveDown, onMoveUp, onMoveDown, onDelete)
            }
            Column(Modifier.padding(end = 12.dp)) {
                PowerStatusPill(power, modifier = Modifier.padding(top = 12.dp))
                if (addr.group != null) {
                    DayTimeline(status = status, now = now, modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun GroupBadge(group: String) {
    Text(
        stringResource(R.string.group_label, group),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .padding(start = 8.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun CardMenu(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_up)) },
                leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                enabled = canMoveUp,
                onClick = { open = false; onMoveUp() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_down)) },
                leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                enabled = canMoveDown,
                onClick = { open = false; onMoveDown() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; onDelete() },
            )
        }
    }
}
