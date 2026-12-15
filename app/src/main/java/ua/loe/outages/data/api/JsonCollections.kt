package ua.loe.outages.data.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Decode Hydra `{ "hydra:member": [...] }` or a bare `[...]` array. */
fun <T> Json.decodeHydraOrArray(
    element: JsonElement,
    serializer: KSerializer<T>,
): List<T> {
    val listSerializer = ListSerializer(serializer)
    return when (element) {
        is JsonArray -> decodeFromJsonElement(listSerializer, element)
        is JsonObject -> {
            val members = element["hydra:member"] ?: element["member"]
            if (members is JsonArray) {
                decodeFromJsonElement(listSerializer, members)
            } else {
                emptyList()
            }
        }
        else -> emptyList()
    }
}
