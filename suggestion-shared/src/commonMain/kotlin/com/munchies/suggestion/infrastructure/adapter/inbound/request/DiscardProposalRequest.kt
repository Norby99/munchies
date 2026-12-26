package com.munchies.suggestion.infrastructure.adapter.inbound.request

import com.munchies.commons.infrastructure.adapter.AuthenticatedRequest
import com.munchies.commons.infrastructure.adapter.JsonEncodable
import com.munchies.commons.infrastructure.adapter.wireJson
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Body of `POST /suggestion/proposals/{id}/discard`. The client has nothing to send but `{}`. */
@JsExport
@Serializable
@SerialName("DiscardProposalRequest")
data class DiscardProposalRequest(
  val userId: String = "",
) : AuthenticatedRequest<DiscardProposalRequest>, JsonEncodable() {
  override fun toJson(): String = wireJson.encodeToString(this)

  /** A gateway route must overwrite any client-supplied user id with the one from the JWT. */
  override fun addId(userId: String): DiscardProposalRequest = copy(userId = userId)
}

@JsExport
fun discardProposalRequestFromJson(json: String): DiscardProposalRequest =
  Json.decodeFromString(json)
