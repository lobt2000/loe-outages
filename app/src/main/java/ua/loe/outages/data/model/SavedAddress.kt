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
    /** Current and future days, as published. */
    val schedules: List<CachedSchedule> = emptyList(),
    /** Final version of past days (one per date, newest last), for statistics. */
    val history: List<CachedSchedule> = emptyList(),
    val menuItemIds: List<Int> = emptyList(),
    val lastDiscoveryEpochMs: Long = 0L,
    val lastError: String? = null,
    /** When a refresh last completed successfully; drives the "updated N min ago" indicator. */
    val lastSuccessEpochMs: Long = 0L,
    val refreshIntervalMinutes: Int = 30,
    val widgetTheme: String = "system",
    /** Wallpaper-based Material You colours in the app (Android 12+). */
    val dynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    /** Minutes before an outage to send the reminder. */
    val reminderLeadMinutes: Int = 30,
    /** Ongoing countdown notification during an outage, and a "power is back" notice at its end. */
    val outageAlertsEnabled: Boolean = true,
    /** Keys like "addrId|yyyy-MM-dd|startMin" already notified for reminders. */
    val notifiedReminders: List<String> = emptyList(),
    /** Request codes of alarms currently scheduled, so they can be cancelled on reschedule. */
    val scheduledAlarmCodes: List<Int> = emptyList(),
)
