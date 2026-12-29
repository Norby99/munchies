package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.commons.domain.port.AuthRole
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.commons.infrastructure.adapter.HttpMethod
import com.munchies.commons.infrastructure.adapter.SimpleAPI
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.errorResponseFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.proposeOrderRequestFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson
import kotlin.js.JsExport
import kotlin.js.Promise

/** `POST /suggestion/proposals`, as routed by gateway-service for customers. */
@JsExport
abstract class JsProposeOrderAPI<E : WebResponse<Any>> :
  ProposalAPI.ProposeOrderAPI<Promise<E>>,
  SimpleAPI<ProposeOrderRequest, OrderProposalResponse>() {
  override fun getMethod(): HttpMethod = HttpMethod.POST
  override fun getPath(): String =
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.PROPOSE_ORDER_PATH

  override fun getPort(): Int = SuggestionServiceConfig.SERVICE_PORT
  override fun getRequiredAuthRole(): AuthRole = AuthRole.CUSTOMER

  abstract override fun proposeOrder(request: ProposeOrderRequest): Promise<E>

  override fun parseRequest(json: String): ProposeOrderRequest = proposeOrderRequestFromJson(json)
  override fun parseResponse(json: String): OrderProposalResponse =
    orderProposalResponseFromJson(json)
  override fun parseError(json: String): ErrorResponse = errorResponseFromJson(json)
}
