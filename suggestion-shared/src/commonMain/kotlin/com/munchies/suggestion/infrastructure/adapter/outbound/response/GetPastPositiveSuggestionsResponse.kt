package com.munchies.suggestion.infrastructure.adapter.outbound.response

import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.wireJson
import com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The user's past positive suggestions at a restaurant, newest first; possibly empty. */
@JsExport
@Serializable
@SerialName("GetPastPositiveSuggestionsResponse")
open class GetPastPositiveSuggestionsResponse(
  override val result: List<PastPositiveSuggestionDTO>,
  override val code: Int = 200,
) : WebResponse<List<PastPositiveSuggestionDTO>>() {
  override fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun getPastPositiveSuggestionsResponseFromJson(json: String): GetPastPositiveSuggestionsResponse =
  Json.decodeFromString(json)
