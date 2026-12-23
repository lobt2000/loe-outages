package ua.loe.outages.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.model.AppCache

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "loe_cache")

class AppDataStore(context: Context) {
    private val store = context.applicationContext.dataStore
    private val key = stringPreferencesKey("app_cache_json")
    private val json = NetworkModule.json

    val cacheFlow: Flow<AppCache> = store.data
        .map { prefs -> decode(prefs[key]) }
        .distinctUntilChanged()

    /** Atomically transforms the cache and returns the committed value. */
    suspend fun update(transform: (AppCache) -> AppCache): AppCache {
        lateinit var committed: AppCache
        store.edit { prefs ->
            committed = transform(decode(prefs[key]))
            prefs[key] = json.encodeToString(AppCache.serializer(), committed)
        }
        return committed
    }

    suspend fun readOnce(): AppCache = cacheFlow.first()

    private fun decode(raw: String?): AppCache =
        raw?.let { runCatching { json.decodeFromString(AppCache.serializer(), it) }.getOrNull() } ?: AppCache()
}
