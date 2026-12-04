package com.example.rmflix.data.model.response

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.annotations.JsonAdapter
import java.lang.reflect.Type

internal data class CharacterPageResponse(
    val info: PageInfoResponse?,
    val results: List<CharacterResponse?>?
)

@JsonAdapter(PageInfoResponseDeserializer::class)
internal data class PageInfoResponse(val next: String?)

internal class PageInfoResponseDeserializer : JsonDeserializer<PageInfoResponse> {
    override fun deserialize(json: JsonElement, type: Type, context: JsonDeserializationContext): PageInfoResponse {
        if (!json.isJsonObject) throw JsonParseException("Expected a pagination object.")
        val next = json.asJsonObject.get("next") ?: throw JsonParseException("Missing info.next.")
        if (next.isJsonNull) return PageInfoResponse(next = null)
        if (!next.isJsonPrimitive || !next.asJsonPrimitive.isString) {
            throw JsonParseException("Expected info.next to be a URL or null.")
        }
        return PageInfoResponse(next.asString)
    }
}
