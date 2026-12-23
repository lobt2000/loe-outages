package ua.loe.outages.data.store

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.model.AppCache
import java.io.InputStream
import java.io.OutputStream

/** Typed store: the decoded [AppCache] is kept in memory, so collectors don't re-decode JSON on every emission. */
private object AppCacheSerializer : Serializer<AppCache> {
    override val defaultValue = AppCache()

    override suspend fun readFrom(input: InputStream): AppCache = try {
        NetworkModule.json.decodeFromString(AppCache.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Cannot read app cache", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Cannot read app cache", e)
    }

    override suspend fun writeTo(t: AppCache, output: OutputStream) {
        output.write(NetworkModule.json.encodeToString(AppCache.serializer(), t).encodeToByteArray())
    }
}

/** Pre-0.2 builds stored the whole cache as one JSON string inside a Preferences DataStore. */
private val Context.legacyPrefs: DataStore<Preferences> by preferencesDataStore(name = "loe_cache")
private val legacyKey = stringPreferencesKey("app_cache_json")

private class LegacyPrefsMigration(private val context: Context) : DataMigration<AppCache> {
    override suspend fun shouldMigrate(currentData: AppCache): Boolean =
        context.legacyPrefs.data.first()[legacyKey] != null

    override suspend fun migrate(currentData: AppCache): AppCache {
        val raw = context.legacyPrefs.data.first()[legacyKey] ?: return currentData
        return runCatching { NetworkModule.json.decodeFromString(AppCache.serializer(), raw) }
            .getOrDefault(currentData)
    }

    override suspend fun cleanUp() {
        context.legacyPrefs.edit { it.remove(legacyKey) }
    }
}

private val Context.cacheStore: DataStore<AppCache> by dataStore(
    fileName = "loe_cache.json",
    serializer = AppCacheSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { AppCache() },
    produceMigrations = { context -> listOf(LegacyPrefsMigration(context)) },
)

class AppDataStore(context: Context) {
    private val store = context.applicationContext.cacheStore

    val cacheFlow: Flow<AppCache> = store.data

    /** Atomically transforms the cache and returns the committed value. */
    suspend fun update(transform: (AppCache) -> AppCache): AppCache = store.updateData { transform(it) }

    suspend fun readOnce(): AppCache = store.data.first()
}
