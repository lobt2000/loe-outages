package ua.loe.outages.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.notify.OutageNotifier
import ua.loe.outages.widget.OutageWidget
import ua.loe.outages.work.OutageReminderScheduler
import ua.loe.outages.work.RefreshWorker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val store = LoeApp.instance.dataStore
    val cache by store.cacheFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val interval = cache?.refreshIntervalMinutes ?: 30
    val theme = cache?.widgetTheme ?: "system"
    val notifications = cache?.notificationsEnabled ?: true

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch {
            store.update { it.copy(notificationsEnabled = granted) }
            if (granted) {
                OutageNotifier.ensureChannel(context)
                OutageReminderScheduler.rescheduleAll(context)
            } else {
                OutageReminderScheduler.rescheduleAll(context)
            }
        }
    }

    fun setNotifications(enabled: Boolean) {
        scope.launch {
            if (enabled && Build.VERSION.SDK_INT >= 33) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@launch
                }
            }
            store.update { it.copy(notificationsEnabled = enabled) }
            if (enabled) OutageNotifier.ensureChannel(context)
            OutageReminderScheduler.rescheduleAll(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Налаштування") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Сповіщення", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Оновлення графіка, зміна групи, за 30 хв до відключення",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = notifications,
                    onCheckedChange = { setNotifications(it) },
                )
            }

            Text("Інтервал оновлення", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                listOf(15, 30, 60).forEach { m ->
                    FilterChip(
                        selected = interval == m,
                        onClick = {
                            scope.launch {
                                store.update { it.copy(refreshIntervalMinutes = m) }
                                RefreshWorker.enqueuePeriodic(LoeApp.instance, m.toLong())
                            }
                        },
                        label = { Text("$m хв") },
                    )
                }
            }
            Text("Тема віджета", style = MaterialTheme.typography.titleSmall)
            Text(
                "Системна підлаштовується під світлу/темну тему телефону",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                listOf("system" to "Системна", "light" to "Світла", "dark" to "Темна").forEach { (id, label) ->
                    FilterChip(
                        selected = theme == id,
                        onClick = {
                            scope.launch {
                                store.update { it.copy(widgetTheme = id) }
                                OutageWidget().updateAll(context)
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}
