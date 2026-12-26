package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.CLOSED_RESTAURANT
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.MENU_ITEM_IDS
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.UNKNOWN_RESTAURANT
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import java.time.Duration
import org.junit.jupiter.api.Test

@MicronautTest(environments = ["prod"], transactional = false)
class ProposalControllerComponentTest : BaseSuggestionController() {

  @Inject
  lateinit var proposals: OrderProposalRepository

  private fun proposeRequest(dto: ProposeOrderDTO): HttpRequest<String> = HttpRequest.POST(
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.PROPOSE_ORDER_PATH,
    ProposeOrderRequest(dto).toJson(),
  )

  private fun getRequest(user: String, id: String): HttpRequest<Any> = HttpRequest.GET(
    SuggestionServiceConfig.SERVICE_PATH +
      SuggestionServiceConfig.GET_PROPOSAL_PATH.replace("{id}", id) +
      "?${SuggestionServiceConfig.USER_ID_QUERY}=$user",
  )

  private fun discardRequest(user: String, id: String): HttpRequest<String> = HttpRequest.POST(
    SuggestionServiceConfig.SERVICE_PATH +
      SuggestionServiceConfig.DISCARD_PROPOSAL_PATH.replace("{id}", id),
    DiscardProposalRequest(user).toJson(),
  )

  /** Reads the answer with the shared parser, as gateway-service does. */
  private fun proposalFrom(request: HttpRequest<*>): OrderProposalDTO =
    orderProposalResponseFromJson(client.toBlocking().retrieve(request)).result

  private fun pizzaFor(user: String, budgetCents: Int? = null) =
    ProposeOrderDTO(user, "pizza", cuisines = listOf("PIZZA"), budgetCents = budgetCents)

  @Test
  fun `proposes orders to two restaurants, which can be read again`() {
    val user = newUser()

    val proposal = proposalFrom(proposeRequest(pizzaFor(user)))

    proposal.status shouldBe "PROPOSED"
    proposal.orders.map { it.restaurantId } shouldBe listOf("pizzeria-1", "pizzeria-2")
    proposal.orders.flatMap { it.lines }.map { it.itemId to it.unitPriceCents } shouldBe
      List(2) { MENU_ITEM_IDS.first() to 950 }
    proposal.totalCents shouldBe 1900
    proposal.overBudgetCents shouldBe 0
    proposalFrom(getRequest(user, proposal.id)) shouldBe proposal
  }

  @Test
  fun `only the request itself is required`() {
    val path = SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.PROPOSE_ORDER_PATH

    proposalFrom(HttpRequest.POST(path, """{"dto":{"userId":"u","request":"pizza"}}"""))
      .status shouldBe "PROPOSED"
  }

  @Test
  fun `uses the restaurants the customer chose, skipping unknown and closed ones`() {
    val dto = ProposeOrderDTO(
      newUser(),
      "pizza",
      restaurantIds = listOf(UNKNOWN_RESTAURANT, CLOSED_RESTAURANT, "chosen"),
    )

    proposalFrom(proposeRequest(dto)).orders.map { it.restaurantId } shouldBe listOf("chosen")
  }

  @Test
  fun `tells how much a proposal exceeds the budget`() {
    val proposal = proposalFrom(proposeRequest(pizzaFor(newUser(), budgetCents = 1500)))

    proposal.budgetCents shouldBe 1500
    proposal.overBudgetCents shouldBe 400
  }

  @Test
  fun `a proposal can be discarded, also twice`() {
    val user = newUser()
    val id = proposalFrom(proposeRequest(pizzaFor(user))).id

    repeat(2) { proposalFrom(discardRequest(user, id)).status shouldBe "DISCARDED" }

    proposalFrom(getRequest(user, id)).status shouldBe "DISCARDED"
  }

  @Test
  fun `another user can neither read nor discard a proposal`() {
    val user = newUser()
    val id = proposalFrom(proposeRequest(pizzaFor(user))).id

    failureOf(getRequest(newUser(), id)) shouldBe HttpStatus.NOT_FOUND
    failureOf(discardRequest(newUser(), id)) shouldBe HttpStatus.NOT_FOUND
    proposalFrom(getRequest(user, id)).status shouldBe "PROPOSED"
  }

  @Test
  fun `an expired proposal can be read but not discarded`() {
    val user = newUser()
    val id = proposalFrom(proposeRequest(pizzaFor(user))).id
    val stored = proposals.findById(ProposalId(id)).shouldNotBeNull()
    val anHour = Duration.ofHours(1)
    proposals.update(
      stored.copy(createdAt = stored.createdAt - anHour, expiresAt = stored.expiresAt - anHour),
    )

    proposalFrom(getRequest(user, id)).status shouldBe "EXPIRED"
    failureOf(discardRequest(user, id)) shouldBe HttpStatus.CONFLICT
  }

  @Test
  fun `answers 400 to a request that makes no sense`() {
    failureOf(proposeRequest(ProposeOrderDTO(newUser(), " "))) shouldBe HttpStatus.BAD_REQUEST
    failureOf(
      proposeRequest(ProposeOrderDTO(newUser(), "pizza", cuisines = listOf("MARTIAN"))),
    ) shouldBe HttpStatus.BAD_REQUEST
  }

  @Test
  fun `answers 404 when no restaurant is found, or none is open`() {
    failureOf(
      proposeRequest(ProposeOrderDTO(newUser(), "curry", cuisines = listOf("THAI"))),
    ) shouldBe HttpStatus.NOT_FOUND
    failureOf(
      proposeRequest(ProposeOrderDTO(newUser(), "any", restaurantIds = listOf(CLOSED_RESTAURANT))),
    ) shouldBe HttpStatus.NOT_FOUND
  }

  @Test
  fun `answers 502 when restaurant-service fails`() {
    restaurantService.failing = true

    failureOf(proposeRequest(pizzaFor(newUser()))) shouldBe HttpStatus.BAD_GATEWAY
  }
}
