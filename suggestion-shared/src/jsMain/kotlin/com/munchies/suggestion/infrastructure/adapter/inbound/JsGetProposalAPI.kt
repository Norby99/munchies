package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.commons.domain.port.AuthRole
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.commons.infrastructure.adapter.HttpMethod
import com.munchies.commons.infrastructure.adapter.SimpleAPI
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.errorResponseFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson
import kotlin.js.JsExport
import kotlin.js.Promise

/** `GET /suggestion/proposals/{id}`, as routed by gateway-service for customers. No body. */
@JsExport
abstract class JsGetProposalAPI<E : WebResponse<Any>> :
  ProposalAPI.GetProposalAPI<Promise<E>>,
  SimpleAPI<Nothing, OrderProposalResponse>() {
  override fun getMethod(): HttpMethod = HttpMethod.GET
  override fun getPath(): String =
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.GET_PROPOSAL_PATH

  override fun getPort(): Int = SuggestionServiceConfig.SERVICE_PORT
  override fun getRequiredAuthRole(): AuthRole = AuthRole.CUSTOMER

  abstract override fun getProposal(id: String, userId: String): Promise<E>

  override fun parseRequest(json: String): Nothing = throw UnsupportedOperationException()
  override fun parseResponse(json: String): OrderProposalResponse =
    orderProposalResponseFromJson(json)
  override fun parseError(json: String): ErrorResponse = errorResponseFromJson(json)
}
