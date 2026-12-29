package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.application.port.inbound.ConfirmProposal
import com.munchies.suggestion.application.port.inbound.DiscardProposal
import com.munchies.suggestion.application.port.inbound.ProposeOrder
import com.munchies.suggestion.application.port.inbound.ProposeOrder.Result
import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.ProposalMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.ProposalMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.EngineTimeoutException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.FactoryException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MalformedResponseException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MenuUnavailableException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalConflictException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.RestaurantNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnexpectedException
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.OrderProposalFixtures.proposed
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/** What the component tests cannot reach with the stub engine, and the mapping. */
class ProposalControllerTest {
  private val request = ProposeOrderRequest(ProposeOrderDTO("user-1", "pizza"))

  private fun controllerReturning(result: Result) = ProposalController(
    mock<ProposeOrder> { on { execute(any()) } doReturn result },
    mock(),
    mock(),
    mock(),
  )

  @Test
  fun `every failure to propose has its own exception`() {
    mapOf(
      Result.InvalidRequest("why") to FactoryException::class,
      Result.NothingAvailable to RestaurantNotFoundException::class,
      Result.RestaurantsUnavailable to MenuUnavailableException::class,
      Result.NothingSuitable to MalformedResponseException::class,
      Result.UnusableAnswer to MalformedResponseException::class,
      Result.EngineFailed to EngineTimeoutException::class,
      Result.NotSaved to UnexpectedException::class,
    ).forEach { (result, expected) ->
      shouldThrowAny { controllerReturning(result).proposeOrder(request) }::class shouldBe expected
    }
  }

  @Test
  fun `a proposal that expired or was confirmed cannot be discarded`() {
    listOf(
      DiscardProposal.Result.ProposalExpired,
      DiscardProposal.Result.ProposalConfirmed,
    ).forEach { result ->
      val discard = mock<DiscardProposal> { on { execute(any(), any()) } doReturn result }
      val controller = ProposalController(mock(), mock(), discard, mock())

      shouldThrowAny {
        controller.discardProposal("id", DiscardProposalRequest("user-1"))
      }::class shouldBe ProposalConflictException::class
    }
  }

  @Test
  fun `every failure to confirm has its own exception`() {
    mapOf(
      ConfirmProposal.Result.InvalidRequest("why") to FactoryException::class,
      ConfirmProposal.Result.ProposalNotFound to ProposalNotFoundException::class,
      ConfirmProposal.Result.ProposalExpired to ProposalConflictException::class,
      ConfirmProposal.Result.ProposalDiscarded to ProposalConflictException::class,
      ConfirmProposal.Result.AlreadySent to ProposalConflictException::class,
      ConfirmProposal.Result.NotSaved to UnexpectedException::class,
    ).forEach { (result, expected) ->
      val confirm = mock<ConfirmProposal> { on { execute(any()) } doReturn result }
      val controller = ProposalController(mock(), mock(), mock(), confirm)
      val request = ConfirmProposalRequest(ConfirmProposalDTO("user-1", emptyList()))

      shouldThrowAny { controller.confirmProposal("id", request) }::class shouldBe expected
    }
  }

  @Test
  fun `the answer tells what became of every order`() {
    fun dtoWith(placement: Placement) = proposed.copy(
      orders = listOf(proposed.orders[0].copy(placement = placement), proposed.orders[1]),
    ).toDTO(proposed.createdAt.plusSeconds(60)).orders.first()

    val placed = dtoWith(Placement.Placed("order-1", totalCents = 2000))
    listOf(placed.status, placed.orderId, placed.placedTotalCents, placed.totalCents) shouldBe
      listOf("PLACED", "order-1", 2000, 1900)
    val refused = dtoWith(Placement.Refused("Full"))
    listOf(
      refused.status,
      refused.failure,
      refused.orderId,
    ) shouldBe listOf("REFUSED", "Full", null)
    dtoWith(Placement.Proposed).status shouldBe "PROPOSED"
    dtoWith(Placement.Unknown).status shouldBe "UNKNOWN"
    dtoWith(Placement.Placing(proposed.createdAt.plusSeconds(1))).status shouldBe "PLACING"
    dtoWith(Placement.Placing(proposed.createdAt)).status shouldBe "UNKNOWN"
  }

  @Test
  fun `the command carries everything in the request`() {
    val now = Instant.now()
    val dto = ProposeOrderDTO("user-1", "pizza", listOf("a"), listOf("PIZZA"), 44.1, 12.2, 3.0, 900)

    dto.toCommand().copy(requestedAt = now) shouldBe
      ProposeOrderCommand(
        "user-1", "pizza",
        listOf(
          "a",
        ),
        listOf("PIZZA"), 44.1, 12.2, 3.0, 900, now,
      )
  }

  @Test
  fun `the answer holds the totals, and the status at that moment`() {
    val dto = proposed.toDTO(proposed.createdAt)

    dto.orders.map { it.totalCents } shouldBe listOf(1900, 1200)
    dto.totalCents shouldBe 3100
    dto.overBudgetCents shouldBe 600
    dto.expiresAt shouldBe "2026-12-26T12:30:00Z"
    dto.status shouldBe "PROPOSED"
    proposed.toDTO(proposed.expiresAt).status shouldBe "EXPIRED"
  }
}
