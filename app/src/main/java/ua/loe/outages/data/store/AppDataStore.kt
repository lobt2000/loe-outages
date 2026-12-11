package ua.loe.outages.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.model.AppCache

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "loe_cache")

class AppDataStore(private val context: Context) {
    private val key = stringPreferencesKey("app_cache_json")
    private val json = NetworkModule.json

    val cacheFlow: Flow<AppCache> = context.dataStore.data.map { prefs ->
        val raw = prefs[key] ?: return@map AppCache()
        runCatching { json.decodeFromString<AppCache>(raw) }.getOrDefault(AppCache())
    }

    suspend fun update(transform: (AppCache) -> AppCache) {
        context.dataStore.edit { prefs ->
            val current = prefs[key]?.let {
                runCatching { json.decodeFromString<AppCache>(it) }.getOrNull()
            } ?: AppCache()
            prefs[key] = json.encodeToString(transform(current))
        }
    }

    suspend fun readOnce(): AppCache = cacheFlow.first()
}
