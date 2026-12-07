package com.munchies.suggestion.infrastructure.adapter.inbound.request

import com.munchies.commons.infrastructure.adapter.AuthenticatedRequest
import com.munchies.commons.infrastructure.adapter.JsonEncodable
import com.munchies.commons.infrastructure.adapter.wireJson
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Body of `POST /suggestion/{id}/feedback`. */
@JsExport
@Serializable
@SerialName("SubmitFeedbackRequest")
data class SubmitFeedbackRequest(
  val dto: FeedbackDTO,
) : AuthenticatedRequest<SubmitFeedbackRequest>, JsonEncodable() {
  override fun toJson(): String = wireJson.encodeToString(this)

  /** A gateway route must overwrite any client-supplied user id with the one from the JWT. */
  override fun addId(userId: String): SubmitFeedbackRequest = copy(dto = dto.copy(userId = userId))
}

@JsExport
fun submitFeedbackRequestFromJson(json: String): SubmitFeedbackRequest = Json.decodeFromString(json)
