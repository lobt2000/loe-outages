package ua.loe.outages.data.api

import org.junit.Assert.assertEquals
import org.junit.Test

class HydraCollectionTest {
    private val json = NetworkModule.json

    @Test
    fun parsesBareArray() {
        val raw = """[{"id":1,"name":"Львів"},{"id":2,"name":"Броди"}]"""
        val parsed = json.decodeFromString(HydraCollection.serializer(CityDto.serializer()), raw)
        assertEquals(2, parsed.member.size)
        assertEquals("Львів", parsed.member[0].name)
    }

    @Test
    fun parsesHydraObject() {
        val raw = """{"hydra:member":[{"id":3,"name":"Тест"}]}"""
        val parsed = json.decodeFromString(HydraCollection.serializer(CityDto.serializer()), raw)
        assertEquals(1, parsed.member.size)
        assertEquals(3, parsed.member[0].id)
    }
}
