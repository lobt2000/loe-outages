package ua.loe.outages.ui.addresses

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.parse.DaySchedule
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.work.LocalChanges
import ua.loe.outages.work.RefreshWorker
import java.time.LocalDate

class AddressesViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LoeApp.instance.dataStore
    private val scheduleRepo = ScheduleRepository(store = store)
    private val addressRepo = AddressRepository(store = store)

    val cache: StateFlow<AppCache?> = store.cacheFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True while a manual refresh is running (or queued for its first attempt). */
    val refreshing: StateFlow<Boolean> = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWorkFlow(RefreshWorker.UNIQUE_ONCE)
        .map { infos ->
            infos.any {
                it.state == WorkInfo.State.RUNNING ||
                    (it.state == WorkInfo.State.ENQUEUED && it.runAttemptCount == 0)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun scheduleFor(cache: AppCache, date: LocalDate): DaySchedule? = scheduleRepo.scheduleForDate(cache, date)

    fun refresh() = RefreshWorker.enqueueNow(getApplication())

    fun move(id: String, delta: Int) = viewModelScope.launch {
        addressRepo.moveAddress(id, delta)
        LocalChanges.apply(getApplication())
    }

    fun delete(id: String) = viewModelScope.launch {
        addressRepo.deleteAddress(id)
        LocalChanges.apply(getApplication())
    }
}
