package com.munchies.suggestion.domain.model.proposal

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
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
}
