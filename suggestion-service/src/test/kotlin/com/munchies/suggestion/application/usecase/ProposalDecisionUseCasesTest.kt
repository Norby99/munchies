package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.DiscardProposal.Result
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.domain.port.OrderProposalRepository
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/** Reading and discarding a stored proposal. */
class ProposalDecisionUseCasesTest {
  private val createdAt = Instant.parse("2026-12-26T12:00:00Z")
  private val proposal = OrderProposal(
    userId = UserId("customer"),
    request = "pizza",
    rationale = "why",
    orders = listOf(
      ProposedOrder(
        RestaurantId("a"),
        "Da Mario",
        listOf(ProposedLine(MenuItemId("pizza"), "Pizza", 1, 850, "")),
      ),
    ),
    budgetCents = null,
    engine = EngineDescriptor("fake", "fake", "v1"),
    createdAt = createdAt,
  )
  private val id = proposal.id.value
  private val discarded = proposal.copy(status = ProposalStatus.DISCARDED)
  private val confirmed = proposal.copy(
    orders = proposal.orders.map { it.copy(placement = Placement.Placed("order-1", 850)) },
  )

  private fun repositoryWith(stored: OrderProposal) = mock<OrderProposalRepository> {
    on { findById(stored.id) } doReturn stored
    on { replace(any()) } doAnswer { it.getArgument(0) }
  }

  private fun discardWith(
    repository: OrderProposalRepository,
    at: Instant = createdAt,
    userId: String = "customer",
    proposalId: String = id,
  ) = DiscardProposalUseCase(
    repository,
    Clock.fixed(at, ZoneOffset.UTC),
  ).execute(userId, proposalId)

  @Test
  fun `a customer reads only their own proposals`() {
    val get = GetProposalUseCase(repositoryWith(proposal))

    get.execute("customer", id) shouldBe proposal
    get.execute("other", id) shouldBe null
    get.execute("customer", "unknown") shouldBe null
  }

  @Test
  fun `discarding is stored`() {
    val repository = repositoryWith(proposal)

    discardWith(repository) shouldBe Result.Discarded(discarded)
    verify(repository).replace(discarded)
  }

  @Test
  fun `discarding again changes nothing`() {
    val repository = repositoryWith(discarded)

    discardWith(repository) shouldBe Result.Discarded(discarded)
    verify(repository, never()).replace(any())
  }

  @Test
  fun `if the proposal changes in the meantime, its new state decides`() {
    mapOf(
      discarded to Result.Discarded(discarded),
      confirmed to Result.ProposalConfirmed,
    ).forEach { (changed, expected) ->
      val repository = mock<OrderProposalRepository> {
        on { findById(proposal.id) }.doReturn(proposal, changed)
        on { replace(any()) } doReturn null
      }

      discardWith(repository) shouldBe expected
    }
  }

  @Test
  fun `a proposal with a placed order is not discarded`() {
    val repository = repositoryWith(confirmed)

    discardWith(repository) shouldBe Result.ProposalConfirmed
    verify(repository, never()).replace(any())
  }

  @Test
  fun `an expired, unknown or foreign proposal is not discarded`() {
    val repository = repositoryWith(proposal)

    discardWith(repository, at = proposal.expiresAt) shouldBe Result.ProposalExpired
    discardWith(repository, proposalId = "unknown") shouldBe Result.ProposalNotFound
    discardWith(repository, userId = "other") shouldBe Result.ProposalNotFound
    verify(repository, never()).replace(any())
  }
}
