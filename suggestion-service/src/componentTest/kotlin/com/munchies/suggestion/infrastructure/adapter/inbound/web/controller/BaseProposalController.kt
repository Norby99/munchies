package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson
import io.micronaut.http.HttpRequest
import jakarta.inject.Inject

/** The requests that the tests on proposals share. */
abstract class BaseProposalController : BaseSuggestionController() {

  @Inject
  lateinit var proposals: OrderProposalRepository

  fun proposeRequest(dto: ProposeOrderDTO): HttpRequest<String> = HttpRequest.POST(
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.PROPOSE_ORDER_PATH,
    ProposeOrderRequest(dto).toJson(),
  )

  fun getRequest(user: String, id: String): HttpRequest<Any> = HttpRequest.GET(
    SuggestionServiceConfig.SERVICE_PATH +
      SuggestionServiceConfig.GET_PROPOSAL_PATH.replace("{id}", id) +
      "?${SuggestionServiceConfig.USER_ID_QUERY}=$user",
  )

  fun discardRequest(user: String, id: String): HttpRequest<String> = HttpRequest.POST(
    SuggestionServiceConfig.SERVICE_PATH +
      SuggestionServiceConfig.DISCARD_PROPOSAL_PATH.replace("{id}", id),
    DiscardProposalRequest(user).toJson(),
  )

  /** Reads the answer with the shared parser, as gateway-service does. */
  fun proposalFrom(request: HttpRequest<*>): OrderProposalDTO =
    orderProposalResponseFromJson(client.toBlocking().retrieve(request)).result

  fun pizzaFor(user: String, budgetCents: Int? = null) =
    ProposeOrderDTO(user, "pizza", cuisines = listOf("PIZZA"), budgetCents = budgetCents)
}
