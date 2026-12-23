package ua.loe.outages.data.repo

import ua.loe.outages.data.model.SavedAddress

data class GroupChange(
    val address: SavedAddress,
    val from: String?,
    val to: String?,
)

/**
 * Group to keep for an address after a recheck: the current one while the building still has it
 * (buildings can span several groups), otherwise the building's most common group, or null.
 */
fun resolveGroup(current: String?, realGroups: List<GroupCount>): String? = when {
    current != null && realGroups.any { it.group == current } -> current
    else -> realGroups.maxByOrNull { it.count }?.group
}

suspend fun AddressRepository.recheckGroups(
    addresses: List<SavedAddress>,
    maxAgeMs: Long = 6L * 60 * 60 * 1000,
): List<GroupChange> {
    val now = System.currentTimeMillis()
    val due = addresses.filter { now - it.groupCheckedAtEpochMs >= maxAgeMs }
    if (due.isEmpty()) return emptyList()

    val touched = mutableListOf<SavedAddress>()
    val changes = mutableListOf<GroupChange>()

    for ((key, addrs) in due.groupBy { it.cityId to it.streetId }) {
        val (cityId, streetId) = key
        val buildings = runCatching { loadBuildings(cityId, streetId) }.getOrNull() ?: continue
        val byName = buildings.associateBy { it.name.trim() }
        for (addr in addrs) {
            val real = byName[addr.buildingName.trim()]?.realGroups ?: continue
            val newGroup = resolveGroup(addr.group, real)
            val updated = addr.copy(group = newGroup, groupCheckedAtEpochMs = now)
            touched += updated
            if (newGroup != addr.group) {
                changes += GroupChange(updated, from = addr.group, to = newGroup)
            }
        }
    }

    // Merge by id: the user may have added/removed addresses while we were on the network.
    applyGroupChecks(touched)
    return changes
}
