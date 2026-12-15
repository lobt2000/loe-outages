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

data class BuildingOption(
    val name: String,
    val groups: List<GroupCount>,
)

data class GroupCount(val group: String, val count: Int)

class AddressRepository(
    private val api: LoeAddressApi = NetworkModule.addressApi,
    private val store: AppDataStore,
) {
    private val ukCollator = Collator.getInstance(Locale("uk", "UA"))

    suspend fun loadAllCities(): List<CityDto> {
        val json = NetworkModule.json
        return json.decodeHydraOrArray(api.cities(), CityDto.serializer())
            .sortedWith(compareBy(ukCollator) { it.name })
    }

    suspend fun loadStreets(cityId: Int): List<StreetDto> {
        val json = NetworkModule.json
        return json.decodeHydraOrArray(api.streets(cityId = cityId), StreetDto.serializer())
            .sortedWith(compareBy(ukCollator) { it.name })
    }

    suspend fun loadBuildings(cityId: Int, streetId: Int): List<BuildingOption> {
        val json = NetworkModule.json
        val accounts = json.decodeHydraOrArray(
            api.accounts(cityId = cityId, streetId = streetId),
            AccountDto.serializer(),
        )
        return groupBuildings(accounts)
    }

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
        }.sortedWith(compareBy(naturalBuildingComparator(), { it.name }))
    }

    suspend fun saveAddress(address: SavedAddress) {
        store.update { cache ->
            cache.copy(addresses = cache.addresses + address)
        }
    }

    suspend fun updateAddresses(addresses: List<SavedAddress>) {
        store.update { it.copy(addresses = addresses) }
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
        group = group?.takeUnless { it.equals("Не входить", ignoreCase = true) },
        groupCheckedAtEpochMs = System.currentTimeMillis(),
    )

    private fun naturalBuildingComparator(): Comparator<String> = Comparator { a, b ->
        val ra = Regex("""(\d+)|(\D+)""").findAll(a.lowercase(Locale("uk", "UA"))).map { it.value }.toList()
        val rb = Regex("""(\d+)|(\D+)""").findAll(b.lowercase(Locale("uk", "UA"))).map { it.value }.toList()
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
