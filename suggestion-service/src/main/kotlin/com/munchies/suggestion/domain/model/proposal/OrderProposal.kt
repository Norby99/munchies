package com.munchies.suggestion.domain.model.proposal

import com.munchies.commons.AggregateRoot
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.RestaurantChoice
import com.munchies.suggestion.domain.model.UserId
import java.time.Duration
import java.time.Instant

/**
 * Orders the assistant proposes for a customer's [request], possibly to several restaurants. It is
 * only a proposal: nothing is ordered until the customer confirms it.
 *
 * Going over the budget does not make it invalid: the customer is told by how much, and decides.
 *
 * @property request The customer's own words: never log them.
 * @property budgetCents The most the customer wants to spend, null if they did not say.
 * @property status As stored: use [statusAt] to know whether it has expired.
 */
data class OrderProposal(
  override val id: ProposalId = ProposalId(),
  val userId: UserId,
  val request: String,
  val rationale: String,
  val orders: List<ProposedOrder>,
  val budgetCents: Int?,
  val engine: EngineDescriptor,
  val createdAt: Instant,
  val expiresAt: Instant = createdAt + VALID_FOR,
  val status: ProposalStatus = ProposalStatus.PROPOSED,
) : AggregateRoot<ProposalId>(id = id) {

  init {
    require(request.isNotBlank() && request.length <= MAX_REQUEST_LENGTH) {
      "The request must have between 1 and $MAX_REQUEST_LENGTH characters"
    }
    require(orders.size in 1..RestaurantChoice.MAX_RESTAURANTS) {
      "A proposal needs between 1 and ${RestaurantChoice.MAX_RESTAURANTS} orders"
    }
    require(orders.distinctBy { it.restaurantId }.size == orders.size) {
      "A restaurant can only have one order"
    }
    require(budgetCents == null || budgetCents > 0) { "The budget must be positive" }
    require(expiresAt > createdAt) { "A proposal cannot expire before it is made" }
    require(status != ProposalStatus.EXPIRED) { "Expiry follows from the clock: it is not stored" }
  }

  val totalCents: Int get() = orders.sumOf { it.totalCents }

  /** How much the total exceeds the budget; 0 if it does not, or if there is no budget. */
  val overBudgetCents: Int
    get() = if (budgetCents == null) 0 else maxOf(0, totalCents - budgetCents)

  fun statusAt(now: Instant): ProposalStatus =
    if (status == ProposalStatus.PROPOSED && now >= expiresAt) ProposalStatus.EXPIRED else status

  /** Discards the proposal on behalf of [by]. Repeating it changes nothing. */
  fun discard(by: UserId, now: Instant): DiscardResult = when {
    by != userId -> DiscardResult.NotOwner
    statusAt(now) == ProposalStatus.EXPIRED -> DiscardResult.Expired
    else -> DiscardResult.Discarded(copy(status = ProposalStatus.DISCARDED))
  }

  /** Result of [discard]. */
  sealed interface DiscardResult {
    /** [proposal] is the updated aggregate to persist. */
    data class Discarded(val proposal: OrderProposal) : DiscardResult

    /** The proposal belongs to another user. */
    data object NotOwner : DiscardResult

    /** Too late: there is nothing left to discard. */
    data object Expired : DiscardResult
  }

  companion object {
    const val MAX_REQUEST_LENGTH = 500

    /** Prices and opening hours change, so a proposal does not hold for long. */
    val VALID_FOR: Duration = Duration.ofMinutes(30)
  }
}
