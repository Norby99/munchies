package com.munchies.suggestion.domain.model.proposal

import com.munchies.commons.AggregateRoot
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.RestaurantChoice
import com.munchies.suggestion.domain.model.RestaurantId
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
 * @property status As stored: use [statusAt] to know what it has become since.
 * @property version Which version of the stored proposal this comes from. Only the repository sets it.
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
  val version: Long = 0,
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
    require(status == ProposalStatus.PROPOSED || status == ProposalStatus.DISCARDED) {
      "$status follows from the clock or from the orders: it is not stored"
    }
    require(status == ProposalStatus.PROPOSED || !hasSentOrder) {
      "A proposal with an order that was sent cannot be discarded"
    }
  }

  val totalCents: Int get() = orders.sumOf { it.totalCents }

  /** How much the total exceeds the budget; 0 if it does not, or if there is no budget. */
  val overBudgetCents: Int
    get() = if (budgetCents == null) 0 else maxOf(0, totalCents - budgetCents)

  /** An order exists, may exist, or is being sent. */
  private val hasSentOrder: Boolean get() = orders.any { !it.placement.canBeSent }

  fun statusAt(now: Instant): ProposalStatus = when {
    status == ProposalStatus.DISCARDED -> status
    hasSentOrder -> ProposalStatus.CONFIRMED
    now >= expiresAt -> ProposalStatus.EXPIRED
    else -> status
  }

  /** Discards the proposal on behalf of [by]. Repeating it changes nothing. */
  fun discard(by: UserId, now: Instant): DiscardResult = when {
    by != userId -> DiscardResult.NotOwner
    statusAt(now) == ProposalStatus.CONFIRMED -> DiscardResult.AlreadyConfirmed
    statusAt(now) == ProposalStatus.EXPIRED -> DiscardResult.Expired
    else -> DiscardResult.Discarded(copy(status = ProposalStatus.DISCARDED))
  }

  /**
   * Starts placing the orders of [restaurantIds] on behalf of [by]. The others can be confirmed
   * later, and so can one that is refused, but only until the proposal expires.
   */
  fun confirm(by: UserId, restaurantIds: List<RestaurantId>, now: Instant): ConfirmResult {
    val chosen = orders.filter { it.restaurantId in restaurantIds }
    return when {
      by != userId -> ConfirmResult.NotOwner
      status == ProposalStatus.DISCARDED -> ConfirmResult.Discarded
      // Also when a restaurant is repeated, or is not in the proposal.
      chosen.isEmpty() || chosen.size != restaurantIds.size -> ConfirmResult.InvalidRestaurants
      chosen.any { !it.placement.canBeSent } -> ConfirmResult.AlreadySent
      now >= expiresAt -> ConfirmResult.Expired
      else -> ConfirmResult.Started(
        chosen.fold(this) { proposal, order ->
          proposal.withPlacement(order.restaurantId, Placement.Placing(now))
        },
      )
    }
  }

  /** The proposal once the order of [restaurantId], which is being placed, has ended as [outcome]. */
  fun record(restaurantId: RestaurantId, outcome: Placement): OrderProposal {
    require(orders.any { it.restaurantId == restaurantId && it.placement is Placement.Placing }) {
      "No order is being placed at this restaurant"
    }
    return withPlacement(restaurantId, outcome)
  }

  private fun withPlacement(restaurantId: RestaurantId, placement: Placement) = copy(
    orders = orders.map {
      if (it.restaurantId == restaurantId) it.copy(placement = placement) else it
    },
  )

  /** Result of [discard]. */
  sealed interface DiscardResult {
    /** [proposal] is the updated aggregate to persist. */
    data class Discarded(val proposal: OrderProposal) : DiscardResult

    /** The proposal belongs to another user. */
    data object NotOwner : DiscardResult

    /** Too late: there is nothing left to discard. */
    data object Expired : DiscardResult

    /** An order was sent, and may exist: it can only be cancelled on its own. */
    data object AlreadyConfirmed : DiscardResult
  }

  /** Result of [confirm]. */
  sealed interface ConfirmResult {
    /** [proposal] must be stored before any order is sent. */
    data class Started(val proposal: OrderProposal) : ConfirmResult

    /** The proposal belongs to another user. */
    data object NotOwner : ConfirmResult

    /** The customer has turned the proposal down. */
    data object Discarded : ConfirmResult

    /** There is no restaurant, or one is repeated or not in the proposal. */
    data object InvalidRestaurants : ConfirmResult

    /** One of the orders exists, may exist, or is being sent. */
    data object AlreadySent : ConfirmResult

    /** Too late: prices and opening hours may have changed. */
    data object Expired : ConfirmResult
  }

  companion object {
    const val MAX_REQUEST_LENGTH = 500

    /** Prices and opening hours change, so a proposal does not hold for long. */
    val VALID_FOR: Duration = Duration.ofMinutes(30)
  }
}
