package ua.loe.outages.data.api

import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface LoeAddressApi {
    @GET("pw_otgs")
    suspend fun otgs(@Query("pagination") pagination: Boolean = false): JsonElement

    @GET("pw_cities")
    suspend fun cities(
        @Query("pagination") pagination: Boolean = false,
        @Query("otg.id") otgId: Int? = null,
    ): JsonElement

    @GET("pw_streets")
    suspend fun streets(
        @Query("pagination") pagination: Boolean = false,
        @Query("city.id") cityId: Int,
    ): JsonElement

    @GET("pw_accounts")
    suspend fun accounts(
        @Query("pagination") pagination: Boolean = false,
        @Query("city.id") cityId: Int,
        @Query("street.id") streetId: Int,
        @Query("buildingName") buildingName: String? = null,
    ): JsonElement
}

interface LoeScheduleApi {
    @GET("menus")
    suspend fun menus(
        @Query("page") page: Int = 1,
        @Query("type") type: String = "photo-grafic",
        @Query("_") cacheBust: Long? = null,
    ): JsonElement

    @GET("menu_items/{id}")
    suspend fun menuItem(
        @Path("id") id: Int,
        @Query("_") cacheBust: Long? = null,
    ): MenuItemDto
}
