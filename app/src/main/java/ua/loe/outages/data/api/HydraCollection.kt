package ua.loe.outages.data.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/**
 * Accepts either classic Hydra collection `{ "hydra:member": [...] }`
 * or a bare JSON array `[...]` (power-api started returning arrays for some endpoints).
 */
@Serializable(with = HydraCollectionSerializer::class)
data class HydraCollection<T>(
    @SerialName("hydra:member") val member: List<T> = emptyList(),
)

class HydraCollectionSerializer<T>(
    private val elementSerializer: KSerializer<T>,
) : KSerializer<HydraCollection<T>> {
    private val listSerializer = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("HydraCollection") {
        element("hydra:member", listSerializer.descriptor)
    }

    override fun deserialize(decoder: Decoder): HydraCollection<T> {
        val json = decoder as? JsonDecoder
            ?: error("HydraCollection only supports JSON")
        val element = json.decodeJsonElement()
        val members = when (element) {
            is JsonArray -> json.json.decodeFromJsonElement(listSerializer, element)
            is JsonObject -> {
                val arr = element["hydra:member"] ?: element["member"]
                if (arr is JsonArray) {
                    json.json.decodeFromJsonElement(listSerializer, arr)
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
        return HydraCollection(members)
    }

    override fun serialize(encoder: Encoder, value: HydraCollection<T>) {
        val json = encoder as? JsonEncoder
            ?: error("HydraCollection only supports JSON")
        json.encodeJsonElement(
            buildJsonObject {
                put("hydra:member", json.json.encodeToJsonElement(listSerializer, value.member))
            },
        )
    }
}
