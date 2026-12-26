package com.munchies.suggestion.infrastructure.adapter.outbound.response

import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.wireJson
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A proposal as it is now: the answer to proposing, reading and discarding one. */
@JsExport
@Serializable
@SerialName("OrderProposalResponse")
open class OrderProposalResponse(
  override val result: OrderProposalDTO,
  override val code: Int = 200,
) : WebResponse<OrderProposalDTO>() {
  override fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun orderProposalResponseFromJson(json: String): OrderProposalResponse = Json.decodeFromString(json)
