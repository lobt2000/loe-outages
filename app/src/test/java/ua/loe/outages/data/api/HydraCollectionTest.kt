package ua.loe.outages.data.api

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class HydraCollectionTest {
    private val json = NetworkModule.json

    @Test
    fun parsesBareArray() {
        val raw = json.parseToJsonElement(
            """[{"id":1,"name":"Львів"},{"id":2,"name":"Броди"}]""",
        )
        val parsed = json.decodeHydraOrArray(raw, CityDto.serializer())
        assertEquals(2, parsed.size)
        assertEquals("Львів", parsed[0].name)
    }

    @Test
    fun parsesHydraObject() {
        val raw = json.parseToJsonElement("""{"hydra:member":[{"id":3,"name":"Тест"}]}""")
        val parsed = json.decodeHydraOrArray(raw, CityDto.serializer())
        assertEquals(1, parsed.size)
        assertEquals(3, parsed[0].id)
    }

    @Test
    fun parsesStreetBareArrayLikePhone() {
        val raw = buildJsonArray {
            add(
                buildJsonObject {
                    put("id", 6458)
                    put("city", "/api/pw_cities/693")
                    put("name", "Шевченка")
                },
            )
        }
        val parsed = json.decodeHydraOrArray(raw, StreetDto.serializer())
        assertEquals(1, parsed.size)
        assertEquals(6458, parsed[0].id)
        assertEquals("Шевченка", parsed[0].name)
    }
}
