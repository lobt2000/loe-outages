package ua.loe.outages.data.repo

import ua.loe.outages.data.api.AccountDto
import ua.loe.outages.data.api.CityDto
import ua.loe.outages.data.api.LoeAddressApi
import ua.loe.outages.data.api.NetworkModule
import ua.loe.outages.data.api.StreetDto
import ua.loe.outages.data.api.decodeHydraOrArray
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.store.AppDataStore
import java.text.Collator
import java.util.Locale
import java.util.UUID

/** Value the LOE API uses for accounts that are not part of any outage group. */
const val NOT_IN_SCHEDULE_GROUP = "Не входить"

fun String.isNotInSchedule(): Boolean = equals(NOT_IN_SCHEDULE_GROUP, ignoreCase = true)

data class BuildingOption(
    val name: String,
    val groups: List<GroupCount>,
) {
    /** Groups excluding the "not in schedule" marker, most common first. */
    val realGroups: List<GroupCount> get() = groups.filterNot { it.group.isNotInSchedule() }
}

data class GroupCount(val group: String, val count: Int)

class AddressRepository(
    private val api: LoeAddressApi = NetworkModule.addressApi,
    private val store: AppDataStore,
) {
    private val ukLocale = Locale("uk", "UA")
    private val ukCollator = Collator.getInstance(ukLocale)
    private val naturalChunks = Regex("""(\d+)|(\D+)""")

    private val json get() = NetworkModule.json

    suspend fun loadAllCities(): List<CityDto> =
        json.decodeHydraOrArray(api.cities(), CityDto.serializer())
            .sortedWith(compareBy(ukCollator) { it.name })

    suspend fun loadStreets(cityId: Int): List<StreetDto> =
        json.decodeHydraOrArray(api.streets(cityId = cityId), StreetDto.serializer())
            .sortedWith(compareBy(ukCollator) { it.name })

    suspend fun loadBuildings(cityId: Int, streetId: Int): List<BuildingOption> =
        groupBuildings(
            json.decodeHydraOrArray(
                api.accounts(cityId = cityId, streetId = streetId),
                AccountDto.serializer(),
            ),
        )

    fun groupBuildings(accounts: List<AccountDto>): List<BuildingOption> {
        val byBuilding = accounts
            .filter { !it.buildingName.isNullOrBlank() }
            .groupBy { it.buildingName!!.trim() }

        return byBuilding.map { (name, list) ->
            val groups = list
                .mapNotNull { it.chergGpv?.trim()?.takeIf { g -> g.isNotEmpty() } }
                .groupingBy { it }
                .eachCount()
                .map { GroupCount(it.key, it.value) }
                .sortedByDescending { it.count }
            BuildingOption(name, groups)
        }.sortedWith(compareBy(naturalBuildingComparator) { it.name })
    }

    suspend fun saveAddress(address: SavedAddress) {
        store.update { cache ->
            cache.copy(addresses = cache.addresses + address)
        }
    }

    /** Moves an address up (delta < 0) or down (delta > 0), reading the list inside the transaction. */
    suspend fun moveAddress(id: String, delta: Int) {
        store.update { cache ->
            val list = cache.addresses.toMutableList()
            val from = list.indexOfFirst { it.id == id }
            val to = from + delta
            if (from < 0 || to !in list.indices) return@update cache
            list.add(to, list.removeAt(from))
            cache.copy(addresses = list)
        }
    }

    /**
     * Writes only the group fields of [checked] by id, so adds/deletes/renames made
     * while a recheck was on the network are not overwritten.
     */
    suspend fun applyGroupChecks(checked: List<SavedAddress>) {
        if (checked.isEmpty()) return
        val byId = checked.associateBy { it.id }
        store.update { cache ->
            cache.copy(
                addresses = cache.addresses.map { cur ->
                    byId[cur.id]?.let { cur.copy(group = it.group, groupCheckedAtEpochMs = it.groupCheckedAtEpochMs) } ?: cur
                },
            )
        }
    }

    suspend fun deleteAddress(id: String) {
        store.update { cache ->
            cache.copy(addresses = cache.addresses.filterNot { it.id == id })
        }
    }

    suspend fun renameAddress(id: String, label: String) {
        store.update { cache ->
            cache.copy(
                addresses = cache.addresses.map {
                    if (it.id == id) it.copy(label = label) else it
                },
            )
        }
    }

    fun newAddress(
        label: String,
        city: CityDto,
        street: StreetDto,
        building: String,
        group: String?,
    ): SavedAddress = SavedAddress(
        id = UUID.randomUUID().toString(),
        label = label.ifBlank { "вул. ${street.name}, $building" },
        otgName = city.otg?.name,
        cityId = city.id,
        cityName = city.name,
        streetId = street.id,
        streetName = street.name,
        buildingName = building,
        group = group?.takeUnless { it.isNotInSchedule() },
        groupCheckedAtEpochMs = System.currentTimeMillis(),
    )

    private val naturalBuildingComparator: Comparator<String> = Comparator { a, b ->
        val ra = naturalChunks.findAll(a.lowercase(ukLocale)).map { it.value }.toList()
        val rb = naturalChunks.findAll(b.lowercase(ukLocale)).map { it.value }.toList()
        val n = minOf(ra.size, rb.size)
        for (i in 0 until n) {
            val x = ra[i]
            val y = rb[i]
            val cmp = if (x[0].isDigit() && y[0].isDigit()) {
                x.toIntOrNull()?.compareTo(y.toIntOrNull() ?: 0) ?: x.compareTo(y)
            } else {
                ukCollator.compare(x, y)
            }
            if (cmp != 0) return@Comparator cmp
        }
        ra.size.compareTo(rb.size)
    }
}
