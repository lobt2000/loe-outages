package ua.loe.outages.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SavedAddress(
    val id: String,
    val label: String,
    val otgName: String? = null,
    val cityId: Int,
    val cityName: String,
    val streetId: Int,
    val streetName: String,
    val buildingName: String,
    val group: String? = null,
    val groupCheckedAtEpochMs: Long = 0L,
)

@Serializable
data class CachedSchedule(
    val dateIso: String,
    val updatedAtIso: String? = null,
    val rawHtml: String,
    val fetchedAtEpochMs: Long,
    val menuItemId: Int,
)

@Serializable
data class AppCache(
    val addresses: List<SavedAddress> = emptyList(),
    val schedules: List<CachedSchedule> = emptyList(),
    val menuItemIds: List<Int> = emptyList(),
    val lastDiscoveryEpochMs: Long = 0L,
    val lastError: String? = null,
    val refreshIntervalMinutes: Int = 30,
    val widgetTheme: String = "system",
    val notificationsEnabled: Boolean = true,
    /** Keys like "addrId|yyyy-MM-dd|startMin" already notified for 30‑min reminders. */
    val notifiedReminders: List<String> = emptyList(),
)
