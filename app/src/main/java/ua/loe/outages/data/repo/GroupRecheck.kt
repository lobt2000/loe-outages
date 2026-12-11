package ua.loe.outages.data.repo

import ua.loe.outages.data.model.SavedAddress

data class GroupChange(
    val address: SavedAddress,
    val from: String?,
    val to: String?,
)

suspend fun AddressRepository.recheckGroups(
    addresses: List<SavedAddress>,
    maxAgeMs: Long = 6L * 60 * 60 * 1000,
): List<GroupChange> {
    if (addresses.isEmpty()) return emptyList()
    val now = System.currentTimeMillis()
    val due = addresses.filter { now - it.groupCheckedAtEpochMs >= maxAgeMs }
    if (due.isEmpty()) return emptyList()

    val changes = mutableListOf<GroupChange>()
    val updated = addresses.toMutableList()

    val byStreet = due.groupBy { it.cityId to it.streetId }
    for ((key, addrs) in byStreet) {
        val (cityId, streetId) = key
        val buildings = runCatching { loadBuildings(cityId, streetId) }.getOrNull() ?: continue
        val byName = buildings.associateBy { it.name.trim() }
        for (addr in addrs) {
            val option = byName[addr.buildingName.trim()] ?: continue
            val real = option.groups.filterNot {
                it.group.equals("Не входить", ignoreCase = true)
            }
            val newGroup = when {
                addr.group != null && real.any { it.group == addr.group } -> addr.group
                real.isEmpty() -> null
                else -> real.maxByOrNull { it.count }?.group
            }
            val touched = addr.copy(
                group = newGroup,
                groupCheckedAtEpochMs = now,
            )
            val idx = updated.indexOfFirst { it.id == addr.id }
            if (idx >= 0) updated[idx] = touched
            if (newGroup != addr.group) {
                changes += GroupChange(touched, from = addr.group, to = newGroup)
            }
        }
    }

    updateAddresses(updated)
    return changes
}
