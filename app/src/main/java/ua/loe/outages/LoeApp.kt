package ua.loe.outages

import android.app.Application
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
        RefreshWorker.enqueuePeriodic(this)
    }

    companion object {
        lateinit var instance: LoeApp
            private set
    }
}
