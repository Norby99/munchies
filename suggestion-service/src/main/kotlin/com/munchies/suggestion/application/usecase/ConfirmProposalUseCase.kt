package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.ConfirmProposal
import com.munchies.suggestion.application.port.inbound.ConfirmProposal.Result
import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand
import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand.ConfirmedOrder
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderDetails
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.OrderProposal.ConfirmResult
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.domain.port.OrderProposalRepository
import java.time.Clock
import java.time.Instant
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorCompletionService
import org.slf4j.LoggerFactory

/**
 * Places the orders of a proposal. The rules (owner only, never twice, not once expired) are the
 * proposal's own.
 *
 * The proposal is stored as being placed before anything is sent, and only if nobody changed it
 * meanwhile: so of two simultaneous confirmations only one sends the orders. If the service stops
 * halfway, those orders are later read as unknown, and are not sent again.
 *
 * @param executor Runs the calls, all at once: one after the other, slow ones would add up to more
 * than the gateway waits. Different restaurants share no time slots, so they cannot compete.
 */
class ConfirmProposalUseCase(
  private val repository: OrderProposalRepository,
  private val placer: OrderPlacer,
  private val executor: Executor,
  private val clock: Clock,
) : ConfirmProposal {

  override fun execute(command: ConfirmProposalCommand): Result {
    val details = try {
      command.orders.map { RestaurantId(it.restaurantId) to command.detailsOf(it) }
    } catch (e: IllegalArgumentException) {
      return Result.InvalidRequest(e.message ?: "Invalid details")
    }
    return confirm(command, details)
  }

  /** Fails with an [IllegalArgumentException], whose message can be shown to the customer. */
  private fun ConfirmProposalCommand.detailsOf(order: ConfirmedOrder): OrderDetails {
    val slotStart = requireNotNull(order.slotStartEpochMs.toLongOrNull()) {
      "The time slot must be in milliseconds since epoch"
    }.let { Instant.ofEpochMilli(it) }
    return when (order.orderType) {
      "DELIVERY" -> OrderDetails.Delivery(
        slotStart = slotStart,
        address = deliveryAddress,
        bellName = bellName,
        phone = customerPhone,
        lat = requireNotNull(lat) { NO_POSITION },
        lng = requireNotNull(lng) { NO_POSITION },
      )
      "TAKEAWAY" -> OrderDetails.Takeaway(slotStart, customerName)
      else -> throw IllegalArgumentException("The order type must be DELIVERY or TAKEAWAY")
    }
  }

  private fun confirm(
    command: ConfirmProposalCommand,
    details: List<Pair<RestaurantId, OrderDetails>>,
  ): Result {
    val stored = repository.findById(ProposalId(command.proposalId))
      ?: return Result.ProposalNotFound
    val result = stored.confirm(UserId(command.userId), details.map { it.first }, clock.instant())
    return when (result) {
      is ConfirmResult.Started -> when (val start = store(result.proposal)) {
        is Start.Stored -> Result.Sent(send(start.proposal, details.toMap()))
        // What the customer can do now depends on what the proposal has become.
        Start.Changed -> confirm(command, details)
        Start.Failed -> Result.NotSaved
      }
      ConfirmResult.InvalidRestaurants ->
        Result.InvalidRequest("Choose restaurants of the proposal, each of them once")
      ConfirmResult.NotOwner -> Result.ProposalNotFound
      ConfirmResult.Discarded -> Result.ProposalDiscarded
      ConfirmResult.AlreadySent -> Result.AlreadySent
      ConfirmResult.Expired -> Result.ProposalExpired
    }
  }

  private sealed interface Start {
    data class Stored(val proposal: OrderProposal) : Start
    data object Changed : Start
    data object Failed : Start
  }

  private fun store(proposal: OrderProposal): Start = try {
    repository.replace(proposal)?.let { Start.Stored(it) } ?: Start.Changed
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    logger.error("Could not confirm proposal {}: nothing was sent", proposal.id.value, e)
    Start.Failed
  }

  /** Sends the orders of these restaurants, and records what becomes of each as soon as it is known. */
  private fun send(
    started: OrderProposal,
    details: Map<RestaurantId, OrderDetails>,
  ): OrderProposal {
    val answers = ExecutorCompletionService<Pair<RestaurantId, Placement>>(executor)
    val sent = started.orders.filter { it.restaurantId in details }
    sent.forEach { order ->
      answers.submit {
        order.restaurantId to place(started, order, details.getValue(order.restaurantId))
      }
    }
    return sent.fold(started) { proposal, _ ->
      val (restaurantId, outcome) = answers.take().get()
      record(proposal, restaurantId, outcome)
    }
  }

  private fun place(
    proposal: OrderProposal,
    order: ProposedOrder,
    details: OrderDetails,
  ): Placement = try {
    placer.place(proposal.userId, order, details)
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    // Type only: the message could quote the details, which are personal.
    logger.error("Order of proposal {} failed: {}", proposal.id.value, e.javaClass.simpleName)
    Placement.Unknown
  }

  /**
   * The proposal with this outcome. The customer gets the true outcome even if it cannot be stored:
   * then the order is later read as unknown, unless the next outcome is stored and brings it along.
   */
  private fun record(
    proposal: OrderProposal,
    restaurantId: RestaurantId,
    outcome: Placement,
  ): OrderProposal {
    logger.info("Proposal {}, {}: {}", proposal.id.value, restaurantId.value, outcome)
    val recorded = proposal.record(restaurantId, outcome)
    return try {
      repository.replace(recorded) ?: recordOnLatest(recorded, restaurantId, outcome)
    } catch (
      @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
      logger.error("Could not store what became of an order of {}", proposal.id.value, e)
      recorded
    }
  }

  /** Another confirmation changed the proposal: it can only have been for other restaurants. */
  private fun recordOnLatest(
    recorded: OrderProposal,
    restaurantId: RestaurantId,
    outcome: Placement,
  ): OrderProposal {
    val latest = repository.findById(recorded.id) ?: return recorded
    val updated = latest.record(restaurantId, outcome)
    return repository.replace(updated) ?: recordOnLatest(updated, restaurantId, outcome)
  }

  private companion object {
    private const val NO_POSITION = "A delivery needs a valid position"
    private val logger = LoggerFactory.getLogger(ConfirmProposalUseCase::class.java)
  }
}
