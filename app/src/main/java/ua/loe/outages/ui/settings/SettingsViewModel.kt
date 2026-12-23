package ua.loe.outages.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.notify.OutageNotifier
import ua.loe.outages.widget.Widgets
import ua.loe.outages.work.OutageReminderScheduler
import ua.loe.outages.work.RefreshWorker

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LoeApp.instance.dataStore

    val cache: StateFlow<AppCache?> = store.cacheFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Persists a notification-related change, then rebuilds the scheduled alarms. */
    private fun updateAlerts(transform: (AppCache) -> AppCache) = viewModelScope.launch {
        val committed = store.update(transform)
        if (committed.notificationsEnabled) OutageNotifier.ensureChannel(getApplication())
        OutageReminderScheduler.rescheduleAll(getApplication())
    }

    fun setNotifications(enabled: Boolean) = updateAlerts { it.copy(notificationsEnabled = enabled) }

    fun setLeadMinutes(minutes: Int) = updateAlerts { it.copy(reminderLeadMinutes = minutes) }

    fun setOutageAlerts(enabled: Boolean) = updateAlerts { it.copy(outageAlertsEnabled = enabled) }

    /** Exact-alarm permission may have changed while we were in system settings. */
    fun onResumed() = viewModelScope.launch { OutageReminderScheduler.rescheduleAll(getApplication()) }

    fun setInterval(minutes: Int) = viewModelScope.launch {
        store.update { it.copy(refreshIntervalMinutes = minutes) }
        RefreshWorker.enqueuePeriodic(getApplication(), minutes.toLong())
    }

    fun setWidgetTheme(theme: String) = viewModelScope.launch {
        store.update { it.copy(widgetTheme = theme) }
        Widgets.updateAll(getApplication())
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        store.update { it.copy(dynamicColor = enabled) }
    }
}
