package ua.loe.outages

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.notify.OutageNotifier
import ua.loe.outages.work.RefreshWorker

class LoeApp : Application() {
    lateinit var dataStore: AppDataStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        dataStore = AppDataStore(this)
        OutageNotifier.ensureChannel(this)
        // KEEP: the user's chosen interval (settings, policy UPDATE) must survive app restarts.
        RefreshWorker.enqueuePeriodic(this, policy = ExistingPeriodicWorkPolicy.KEEP)
    }

    companion object {
        lateinit var instance: LoeApp
            private set
    }
}
