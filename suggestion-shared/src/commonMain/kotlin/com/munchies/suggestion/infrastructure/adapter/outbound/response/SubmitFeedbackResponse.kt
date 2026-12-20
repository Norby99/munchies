package com.munchies.suggestion.infrastructure.adapter.outbound.response

import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.wireJson
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@JsExport
@Serializable
@SerialName("SubmitFeedbackResponse")
open class SubmitFeedbackResponse(
  override val result: String = "Feedback recorded",
  override val code: Int = 200,
) : WebResponse<String>() {
  override fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun submitFeedbackResponseFromJson(json: String): SubmitFeedbackResponse =
  Json.decodeFromString(json)
