package ua.loe.outages.ui.details

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.domain.OutageStats
import ua.loe.outages.domain.PeriodStats
import ua.loe.outages.work.LocalChanges
import java.time.LocalDate

class DetailsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LoeApp.instance.dataStore
    private val scheduleRepo = ScheduleRepository(store = store)
    private val addressRepo = AddressRepository(store = store)

    val cache: StateFlow<AppCache?> = store.cacheFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun schedulesByDate(cache: AppCache): Map<LocalDate, DaySchedule> = scheduleRepo.schedulesByDate(cache)

    /** Last 7 days ending today, from history plus the current schedules. */
    fun weekStats(cache: AppCache, group: String, today: LocalDate): PeriodStats =
        OutageStats.period(
            schedules = scheduleRepo.parseHistory(cache) + scheduleRepo.parseCached(cache),
            group = group,
            lastDay = today,
        )

    fun rename(id: String, label: String) = viewModelScope.launch {
        addressRepo.renameAddress(id, label)
        LocalChanges.apply(getApplication())
    }

    fun delete(id: String, onDeleted: () -> Unit) = viewModelScope.launch {
        addressRepo.deleteAddress(id)
        LocalChanges.apply(getApplication())
        onDeleted()
    }
}
