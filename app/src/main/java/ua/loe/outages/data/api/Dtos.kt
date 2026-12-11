package ua.loe.outages.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class HydraCollection<T>(
    @SerialName("hydra:member") val member: List<T> = emptyList(),
)

@Serializable
data class OtgDto(
    val id: Int,
    val name: String = "",
)

@Serializable
data class CityDto(
    val id: Int,
    val name: String = "",
    val otg: OtgRef? = null,
)

@Serializable
data class OtgRef(
    val id: Int? = null,
    val name: String? = null,
)

@Serializable
data class StreetDto(
    val id: Int,
    val name: String = "",
)

@Serializable
data class AccountDto(
    val id: Int? = null,
    val buildingName: String? = null,
    val chergGpv: String? = null,
)

@Serializable
data class MenusResponse(
    @SerialName("hydra:member") val member: List<MenuDto> = emptyList(),
)

@Serializable
data class MenuDto(
    val id: Int? = null,
    val menuItems: List<MenuItemDto> = emptyList(),
)

@Serializable
data class MenuItemDto(
    val id: Int,
    val name: String? = null,
    val rawHtml: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val children: List<JsonElement> = emptyList(),
)
