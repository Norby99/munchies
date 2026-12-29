package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.MENU_ITEM_IDS
import com.munchies.suggestion.fixtures.FakeSchedulerService.Companion.FAILURE
import com.munchies.suggestion.fixtures.FakeSchedulerService.Companion.TOTAL_CENTS
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmedOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import java.time.Duration
import org.junit.jupiter.api.Test

/** Every proposal here has one order at `pizzeria-1` and one at `pizzeria-2`. */
@MicronautTest(environments = ["prod"], transactional = false)
class ConfirmProposalComponentTest : BaseProposalController() {
  private val slot = "1798311600000"

  private fun takeaway(restaurant: String) = ConfirmedOrderDTO(restaurant, "TAKEAWAY", slot)

  private fun confirmRequest(id: String, dto: ConfirmProposalDTO): HttpRequest<String> =
    HttpRequest.POST(
      SuggestionServiceConfig.SERVICE_PATH +
        SuggestionServiceConfig.CONFIRM_PROPOSAL_PATH.replace("{id}", id),
      ConfirmProposalRequest(dto).toJson(),
    )

  private fun confirmRequest(user: String, id: String, vararg restaurants: String) = confirmRequest(
    id,
    ConfirmProposalDTO(user, restaurants.map { takeaway(it) }, customerName = "Ada"),
  )

  private fun proposalOf(user: String): String = proposalFrom(proposeRequest(pizzaFor(user))).id

  private fun OrderProposalDTO.statuses() = orders.map { it.status }

  @Test
  fun `places a delivery and a takeaway, which can be read again`() {
    val user = newUser()
    val id = proposalOf(user)
    val dto = ConfirmProposalDTO(
      user,
      listOf(ConfirmedOrderDTO("pizzeria-1", "DELIVERY", slot), takeaway("pizzeria-2")),
      customerName = "Ada",
      customerPhone = "0547123456",
      deliveryAddress = "Via Roma 1",
      bellName = "Rossi",
      lat = 44.1,
      lng = 12.2,
    )

    val confirmed = proposalFrom(confirmRequest(id, dto))

    confirmed.status shouldBe "CONFIRMED"
    confirmed.statuses() shouldBe listOf("PLACED", "PLACED")
    confirmed.orders.map { it.orderId } shouldBe
      listOf("order-at-pizzeria-1", "order-at-pizzeria-2")
    confirmed.orders.map { it.totalCents to it.placedTotalCents } shouldBe
      List(2) { 950 to TOTAL_CENTS }
    proposalFrom(getRequest(user, id)) shouldBe confirmed

    val sent = schedulerService.requests.toMap()
    sent.values.map { it["customerId"].asText() } shouldBe listOf(user, user)
    sent.getValue("pizzeria-1")["deliveryAddress"].asText() shouldBe "Via Roma 1"
    sent.getValue("pizzeria-1")["items"].toString() shouldBe
      """[{"menuItemId":"${MENU_ITEM_IDS.first()}","quantity":1}]"""
    sent.getValue("pizzeria-2")["customerName"].asText() shouldBe "Ada"
  }

  @Test
  fun `a refused order can be confirmed again, without sending the other one twice`() {
    val user = newUser()
    val id = proposalOf(user)
    schedulerService.failures["pizzeria-2"] = 409

    val first = proposalFrom(confirmRequest(user, id, "pizzeria-1", "pizzeria-2"))
    schedulerService.failures.clear()
    val second = proposalFrom(confirmRequest(user, id, "pizzeria-2"))

    first.statuses() shouldBe listOf("PLACED", "REFUSED")
    first.orders[1].failure shouldBe FAILURE
    second.statuses() shouldBe listOf("PLACED", "PLACED")
    second.orders[1].failure shouldBe null
    schedulerService.requests.count { it.first == "pizzeria-1" } shouldBe 1
  }

  @Test
  fun `an order that may exist is not sent again`() {
    val user = newUser()
    val id = proposalOf(user)
    schedulerService.failures["pizzeria-1"] = 502

    proposalFrom(confirmRequest(user, id, "pizzeria-1")).statuses() shouldBe
      listOf("UNKNOWN", "PROPOSED")
    failureOf(confirmRequest(user, id, "pizzeria-1")) shouldBe HttpStatus.CONFLICT
    schedulerService.requests.size shouldBe 1
  }

  @Test
  fun `of simultaneous confirmations, only one sends the orders`() {
    val user = newUser()
    val id = proposalOf(user)

    // A request each: the client changes the one it sends, so threads cannot share it.
    val sent = (1..8).toList().parallelStream()
      .map { confirmRequest(user, id, "pizzeria-1", "pizzeria-2") }
      .filter { runCatching { proposalFrom(it) }.isSuccess }
      .count()

    sent shouldBe 1L
    schedulerService.requests.map { it.first }.sorted() shouldBe listOf("pizzeria-1", "pizzeria-2")
    proposalFrom(getRequest(user, id)).statuses() shouldBe listOf("PLACED", "PLACED")
  }

  @Test
  fun `a confirmed proposal cannot be discarded, nor a discarded one confirmed`() {
    val user = newUser()
    val confirmed = proposalOf(user)
    val discarded = proposalOf(user)

    proposalFrom(confirmRequest(user, confirmed, "pizzeria-1"))
    proposalFrom(discardRequest(user, discarded))

    failureOf(discardRequest(user, confirmed)) shouldBe HttpStatus.CONFLICT
    failureOf(confirmRequest(user, discarded, "pizzeria-1")) shouldBe HttpStatus.CONFLICT
  }

  @Test
  fun `another user cannot confirm a proposal, and nobody can once it has expired`() {
    val user = newUser()
    val id = proposalOf(user)

    failureOf(confirmRequest(newUser(), id, "pizzeria-1")) shouldBe HttpStatus.NOT_FOUND
    failureOf(confirmRequest(user, "unknown", "pizzeria-1")) shouldBe HttpStatus.NOT_FOUND

    val stored = proposals.findById(ProposalId(id)).shouldNotBeNull()
    val anHour = Duration.ofHours(1)
    proposals.update(
      stored.copy(createdAt = stored.createdAt - anHour, expiresAt = stored.expiresAt - anHour),
    )
    failureOf(confirmRequest(user, id, "pizzeria-1")) shouldBe HttpStatus.CONFLICT
    schedulerService.requests.shouldBeEmpty()
  }

  @Test
  fun `answers 400 to incomplete details or wrong restaurants`() {
    val user = newUser()
    val id = proposalOf(user)

    listOf(
      confirmRequest(user, id),
      confirmRequest(user, id, "pizzeria-1", "pizzeria-1"),
      confirmRequest(user, id, "pizzeria-3"),
      confirmRequest(id, ConfirmProposalDTO(user, listOf(takeaway("pizzeria-1")))),
      confirmRequest(
        id,
        ConfirmProposalDTO(user, listOf(ConfirmedOrderDTO("pizzeria-1", "DELIVERY", slot))),
      ),
    ).forEach { failureOf(it) shouldBe HttpStatus.BAD_REQUEST }
    schedulerService.requests.shouldBeEmpty()
  }
}
