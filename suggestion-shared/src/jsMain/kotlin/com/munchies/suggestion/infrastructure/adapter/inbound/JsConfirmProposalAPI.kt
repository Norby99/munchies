package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.commons.domain.port.AuthRole
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.commons.infrastructure.adapter.HttpMethod
import com.munchies.commons.infrastructure.adapter.SimpleAPI
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.errorResponseFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.confirmProposalRequestFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson
import kotlin.js.JsExport
import kotlin.js.Promise

/** `POST /suggestion/proposals/{id}/confirm`, as routed by gateway-service for customers. */
@JsExport
abstract class JsConfirmProposalAPI<E : WebResponse<Any>> :
  ProposalAPI.ConfirmProposalAPI<Promise<E>>,
  SimpleAPI<ConfirmProposalRequest, OrderProposalResponse>() {
  override fun getMethod(): HttpMethod = HttpMethod.POST
  override fun getPath(): String =
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.CONFIRM_PROPOSAL_PATH

  override fun getPort(): Int = SuggestionServiceConfig.SERVICE_PORT
  override fun getRequiredAuthRole(): AuthRole = AuthRole.CUSTOMER

  abstract override fun confirmProposal(id: String, request: ConfirmProposalRequest): Promise<E>

  override fun parseRequest(json: String): ConfirmProposalRequest =
    confirmProposalRequestFromJson(json)
  override fun parseResponse(json: String): OrderProposalResponse =
    orderProposalResponseFromJson(json)
  override fun parseError(json: String): ErrorResponse = errorResponseFromJson(json)
}
