package com.munchies.suggestion.domain.model.proposal

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal.ConfirmResult
import com.munchies.suggestion.domain.model.proposal.OrderProposal.DiscardResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Test

class OrderProposalTest {
  private val now = Instant.parse("2026-12-26T12:00:00Z")
  private val expiry = now + Duration.ofMinutes(30)
  private val customer = UserId("customer")
  private val a = RestaurantId("a")
  private val b = RestaurantId("b")
  private val placed = Placement.Placed("order-1", totalCents = 2100)
  private val refused = Placement.Refused("That time slot is full")

  private fun line(quantity: Int = 2, unitPriceCents: Int = 1000, id: String = "item") =
    ProposedLine(MenuItemId(id), "Pizza", quantity, unitPriceCents, "classic")

  private fun order(restaurant: String, vararg lines: ProposedLine) =
    ProposedOrder(RestaurantId(restaurant), "Name of $restaurant", lines.toList())

  /** Two orders, 35.00 in total. */
  private fun proposal(
    orders: List<ProposedOrder> = listOf(order("a", line()), order("b", line(quantity = 3, 500))),
    budgetCents: Int? = null,
    request: String = "pizza for three",
  ) = OrderProposal(
    userId = customer,
    request = request,
    rationale = "why",
    orders = orders,
    budgetCents = budgetCents,
    engine = EngineDescriptor("stub", "stub", "v1"),
    createdAt = now,
  )

  /** Confirms these restaurants, and records how each order ended. */
  private fun OrderProposal.confirmed(
    vararg outcomes: Pair<RestaurantId, Placement>,
  ): OrderProposal {
    val started = confirm(customer, outcomes.map { it.first }, now) as ConfirmResult.Started
    return outcomes.fold(started.proposal) { proposal, (id, outcome) ->
      proposal.record(id, outcome)
    }
  }

  private fun OrderProposal.placements() = orders.map { it.placement }

  // --- Totals ---

  @Test
  fun `the total is the sum of the orders`() {
    proposal().totalCents shouldBe 3500
  }

  @Test
  fun `only what exceeds the budget is over it`() {
    mapOf(null to 0, 4000 to 0, 3500 to 0, 3499 to 1, 1000 to 2500).forEach { (budget, over) ->
      proposal(budgetCents = budget).overBudgetCents shouldBe over
    }
  }

  @Test
  fun `the largest proposal possible has an exact total`() {
    val lines = (1..60).map { line(quantity = 50, unitPriceCents = 100_000, id = "item-$it") }
    val orders = (1..5).map { order("r$it", *lines.toTypedArray()) }

    proposal(orders).totalCents shouldBe 1_500_000_000
  }

  // --- Invariants ---

  @Test
  fun `refuses what cannot be a proposal`() {
    listOf<() -> Any>(
      { proposal(orders = emptyList()) },
      { proposal(orders = listOf(order("a", line()), order("a", line()))) },
      { proposal(orders = (1..6).map { order("r$it", line()) }) },
      { proposal(budgetCents = 0) },
      { proposal(request = " ") },
      { proposal(request = "a".repeat(501)) },
      { proposal().copy(status = ProposalStatus.EXPIRED) },
      { proposal().copy(status = ProposalStatus.CONFIRMED) },
      { proposal().confirmed(a to placed).copy(status = ProposalStatus.DISCARDED) },
      { proposal().copy(expiresAt = now) },
      { order("a") },
      { order("a", line(), line()) },
      { order("a", *(1..61).map { line(id = "item-$it") }.toTypedArray()) },
      { line(quantity = 0) },
      { line(quantity = 51) },
      { line(unitPriceCents = -1) },
      { line(unitPriceCents = 100_001) },
    ).forEach { shouldThrow<IllegalArgumentException> { it() } }
  }

  // --- Expiry ---

  @Test
  fun `expires after thirty minutes`() {
    proposal().expiresAt shouldBe expiry
    proposal().statusAt(expiry.minusMillis(1)) shouldBe ProposalStatus.PROPOSED
    proposal().statusAt(expiry) shouldBe ProposalStatus.EXPIRED
  }

  // --- Discard ---

  @Test
  fun `the customer can discard it, also twice and after it would have expired`() {
    val proposal = proposal()
    val discarded = proposal.copy(status = ProposalStatus.DISCARDED)

    proposal.discard(customer, now) shouldBe DiscardResult.Discarded(discarded)
    discarded.statusAt(expiry) shouldBe ProposalStatus.DISCARDED
    discarded.discard(customer, expiry) shouldBe DiscardResult.Discarded(discarded)
  }

  @Test
  fun `an expired proposal cannot be discarded`() {
    proposal().discard(customer, expiry) shouldBe DiscardResult.Expired
  }

  @Test
  fun `another user cannot discard it, whatever its state`() {
    val other = UserId("other")

    proposal().discard(other, now) shouldBe DiscardResult.NotOwner
    proposal().discard(other, expiry) shouldBe DiscardResult.NotOwner
  }

  @Test
  fun `it cannot be discarded once an order was sent, unless all of them were refused`() {
    val sending = (proposal().confirm(customer, listOf(a), now) as ConfirmResult.Started).proposal

    sending.discard(customer, now) shouldBe DiscardResult.AlreadyConfirmed
    listOf(placed, Placement.Unknown).forEach {
      val proposal = proposal().confirmed(a to it, b to refused)
      proposal.discard(customer, now) shouldBe DiscardResult.AlreadyConfirmed
      proposal.discard(customer, expiry) shouldBe DiscardResult.AlreadyConfirmed
    }
    val allRefused = proposal().confirmed(a to refused, b to refused)
    allRefused.discard(customer, now) shouldBe
      DiscardResult.Discarded(allRefused.copy(status = ProposalStatus.DISCARDED))
  }

  // --- Confirm ---

  @Test
  fun `confirming marks only the chosen orders as being placed`() {
    val result = proposal().confirm(customer, listOf(b), now) as ConfirmResult.Started

    result.proposal.placements() shouldBe listOf(Placement.Proposed, Placement.Placing(now))
    result.proposal.statusAt(now) shouldBe ProposalStatus.CONFIRMED
  }

  @Test
  fun `the other orders can be confirmed later`() {
    proposal().confirmed(a to placed).confirmed(b to refused).placements() shouldBe
      listOf(placed, refused)
  }

  @Test
  fun `a refused order can be confirmed again, until the proposal expires`() {
    val proposal = proposal().confirmed(a to placed, b to refused)

    proposal.confirm(customer, listOf(b), expiry.minusMillis(1)) shouldBe
      ConfirmResult.Started(
        proposal.copy(
          orders = listOf(
            proposal.orders[0],
            proposal.orders[1].copy(placement = Placement.Placing(expiry.minusMillis(1))),
          ),
        ),
      )
    proposal.confirm(customer, listOf(b), expiry) shouldBe ConfirmResult.Expired
  }

  @Test
  fun `an order that exists, or may exist, is never sent again`() {
    val sending = (proposal().confirm(customer, listOf(a), now) as ConfirmResult.Started).proposal
    val sent = listOf(placed, Placement.Unknown).map { proposal().confirmed(a to it) } + sending

    sent.forEach {
      it.confirm(customer, listOf(a), now) shouldBe ConfirmResult.AlreadySent
      it.confirm(customer, listOf(a, b), now) shouldBe ConfirmResult.AlreadySent
      it.confirm(customer, listOf(a), expiry) shouldBe ConfirmResult.AlreadySent
    }
  }

  @Test
  fun `refuses restaurants that are missing, repeated or not in the proposal`() {
    listOf(emptyList(), listOf(a, a), listOf(a, RestaurantId("c"))).forEach {
      proposal().confirm(customer, it, now) shouldBe ConfirmResult.InvalidRestaurants
    }
  }

  @Test
  fun `a proposal that is expired, discarded or of another user cannot be confirmed`() {
    val discarded = proposal().copy(status = ProposalStatus.DISCARDED)

    proposal().confirm(customer, listOf(a), expiry) shouldBe ConfirmResult.Expired
    discarded.confirm(customer, listOf(a), now) shouldBe ConfirmResult.Discarded
    discarded.confirm(UserId("other"), listOf(a), now) shouldBe ConfirmResult.NotOwner
  }

  @Test
  fun `a proposal with an order that exists, or may exist, does not expire`() {
    listOf(placed, Placement.Unknown).forEach {
      proposal().confirmed(a to it).statusAt(expiry) shouldBe ProposalStatus.CONFIRMED
    }
    val allRefused = proposal().confirmed(a to refused)
    allRefused.statusAt(now) shouldBe ProposalStatus.PROPOSED
    allRefused.statusAt(expiry) shouldBe ProposalStatus.EXPIRED
  }

  @Test
  fun `without an answer for a minute, nobody knows whether the order was placed`() {
    val placing = Placement.Placing(now)

    placing.at(now.plusMillis(59_999)) shouldBe placing
    placing.at(now.plusSeconds(60)) shouldBe Placement.Unknown
    placed.at(expiry) shouldBe placed
  }

  @Test
  fun `only an order that is being placed can get an outcome`() {
    val proposal = proposal().confirmed(a to placed)

    shouldThrow<IllegalArgumentException> { proposal.record(a, refused) }
    shouldThrow<IllegalArgumentException> { proposal.record(b, placed) }
  }
}
