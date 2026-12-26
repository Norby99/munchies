package com.munchies.suggestion.infrastructure.adapter.inbound.request

import com.munchies.commons.infrastructure.adapter.AuthenticatedRequest
import com.munchies.commons.infrastructure.adapter.JsonEncodable
import com.munchies.commons.infrastructure.adapter.wireJson
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Body of `POST /suggestion/proposals/{id}/confirm`. */
@JsExport
@Serializable
@SerialName("ConfirmProposalRequest")
data class ConfirmProposalRequest(
  val dto: ConfirmProposalDTO,
) : AuthenticatedRequest<ConfirmProposalRequest>, JsonEncodable() {
  override fun toJson(): String = wireJson.encodeToString(this)

  /** A gateway route must overwrite any client-supplied user id with the one from the JWT. */
  override fun addId(userId: String): ConfirmProposalRequest = copy(dto = dto.copy(userId = userId))
}

@JsExport
fun confirmProposalRequestFromJson(json: String): ConfirmProposalRequest =
  Json.decodeFromString(json)
