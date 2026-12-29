package com.munchies.suggestion.infrastructure.adapter.inbound.json

import com.munchies.suggestion.domain.port.JsonParser
import com.munchies.suggestion.domain.port.JsonParser.JsonParserResult.Companion.JsonParserSuccess
import com.munchies.suggestion.domain.port.JsonParser.JsonParserResult.Companion.MalformedJsonParserResult
import dev.langchain4j.internal.Json

/**
 * Parses into [type]. A missing field is malformed, but a null inside a list is not noticed: Kotlin's
 * types do not hold for what is in a parsed list.
 */
class Lang4JJsonParser<Output : Any>(
  private val type: Class<Output>,
) : JsonParser<Output> {

  override fun parse(raw: String): JsonParser.JsonParserResult<Output> {
    // The JSON text "null" parses to no object at all.
    val parsed: Output? = try {
      Json.fromJson(raw, type)
    } catch (_: Exception) {
      null
    }
    return parsed?.let { JsonParserSuccess(it) } ?: MalformedJsonParserResult
  }
}
