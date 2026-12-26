package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.ProposeOrder
import com.munchies.suggestion.application.port.inbound.ProposeOrder.Result
import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantChoice
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SearchArea
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.model.proposal.ProposalOffer
import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalRequest
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.FailedProposal
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.UnreadableProposal
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Found
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.InvalidSearch
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import org.slf4j.LoggerFactory

/**
 * Finds the restaurants, reads their menus, asks [engine] to choose among the dishes that can be
 * ordered now, and stores the proposal.
 *
 * The gateway stops waiting after 45 s, and the model alone can take 30: so no further menu is
 * fetched after [MENU_WINDOW], and the engine is not asked again after [RETRY_WINDOW], both counted
 * from the arrival of the request. A call already started is not interrupted.
 *
 * Unlike the history of suggestions, storing is not best effort: a proposal that is not stored
 * could never be confirmed.
 *
 * @param clock Its zone is the restaurants' one, in which their opening hours are written.
 */
class ProposeOrderUseCase(
  private val finder: RestaurantFinder,
  private val menuProvider: RestaurantMenuProvider,
  private val engine: ProposalEngine,
  private val repository: OrderProposalRepository,
  private val clock: Clock,
) : ProposeOrder {

  override fun execute(command: ProposeOrderCommand): Result {
    command.problem()?.let { return Result.InvalidRequest(it) }
    return when (val result = find(command)) {
      is Found -> proposeFrom(result.restaurants, command)
      InvalidSearch -> Result.InvalidRequest("Unknown cuisine, or position out of range")
      Unavailable -> Result.RestaurantsUnavailable
    }
  }

  /** Why the request makes no sense, or null if it does. Restaurant-service checks the rest. */
  private fun ProposeOrderCommand.problem(): String? = when {
    request.isBlank() || request.trim().length > OrderProposal.MAX_REQUEST_LENGTH ->
      "The request must have between 1 and ${OrderProposal.MAX_REQUEST_LENGTH} characters"
    budgetCents != null && budgetCents <= 0 -> "The budget must be positive"
    hasPosition() && (lat == null || lng == null) -> "A position needs both lat and lng"
    restaurantIds.isNotEmpty() -> problemWithRestaurants()
    else -> null
  }

  private fun ProposeOrderCommand.problemWithRestaurants(): String? = when {
    cuisines.isNotEmpty() || hasPosition() ->
      "Choose either restaurants, or cuisines and a position"
    restaurantIds.any { it.isBlank() } -> "A restaurant id cannot be blank"
    restaurantIds.distinct().size > RestaurantChoice.MAX_RESTAURANTS ->
      "At most ${RestaurantChoice.MAX_RESTAURANTS} restaurants can be chosen"
    else -> null
  }

  private fun ProposeOrderCommand.hasPosition() = lat != null || lng != null || radiusKm != null

  private fun find(command: ProposeOrderCommand): FinderResult {
    if (command.restaurantIds.isNotEmpty()) {
      return finder.find(command.restaurantIds.map { RestaurantId(it) })
    }
    val area = if (command.lat != null && command.lng != null) {
      SearchArea(command.lat, command.lng, command.radiusKm)
    } else {
      null
    }
    return finder.search(command.cuisines, area)
  }

  private fun proposeFrom(found: List<Restaurant>, command: ProposeOrderCommand): Result {
    val chosen = RestaurantChoice.among(found, command.cuisines)
    val menus = fetchMenus(chosen, command)
    val offer = ProposalOffer.of(menus.read, LocalDateTime.now(clock))
    return when {
      !offer.isEmpty -> askUntilUsable(offer, command)
      menus.someMissing -> Result.RestaurantsUnavailable
      else -> Result.NothingAvailable
    }
  }

  /** [someMissing] if a menu could not be fetched, or there was no time to. */
  private data class Menus(val read: Map<Restaurant, List<MenuItem>>, val someMissing: Boolean)

  /** The menus that can be read in time. The first one is always tried. */
  private fun fetchMenus(restaurants: List<Restaurant>, command: ProposeOrderCommand): Menus {
    val read = linkedMapOf<Restaurant, List<MenuItem>>()
    var someMissing = false
    restaurants.forEachIndexed { index, restaurant ->
      if (index > 0 && !command.isWithin(MENU_WINDOW)) {
        someMissing = true
        return@forEachIndexed
      }
      when (val menu = menuProvider.getMenu(restaurant.id)) {
        is MenuResult.Companion.Success -> read[restaurant] = menu.items
        MenuResult.Companion.RestaurantNotFound -> Unit
        MenuResult.Companion.Unavailable -> someMissing = true
      }
    }
    return Menus(read, someMissing)
  }

  private fun askUntilUsable(offer: ProposalOffer, command: ProposeOrderCommand): Result {
    val request = ProposalRequest(offer, command.request.trim(), command.budgetCents)
    var attempts = 0
    var result: Result
    do {
      attempts++
      result = when (val answer = engine.propose(request)) {
        is Drafted -> resultOf(answer.draft, request, command)
        UnreadableProposal -> Result.UnusableAnswer
        FailedProposal -> Result.EngineFailed
      }
      val retryable = result == Result.UnusableAnswer || result == Result.EngineFailed
    } while (retryable && attempts < MAX_ATTEMPTS && command.isWithin(RETRY_WINDOW))
    return result
  }

  private fun resultOf(
    draft: ProposalDraft,
    request: ProposalRequest,
    command: ProposeOrderCommand,
  ): Result {
    if (draft.items.isEmpty()) return Result.NothingSuitable
    val orders = request.offer.ordersFrom(draft)
    if (orders.isEmpty()) return Result.UnusableAnswer
    return store(
      OrderProposal(
        userId = UserId(command.userId),
        request = request.text,
        rationale = draft.rationale,
        orders = orders,
        budgetCents = request.budgetCents,
        engine = engine.descriptor,
        createdAt = clock.instant(),
      ),
    )
  }

  private fun store(proposal: OrderProposal): Result = try {
    repository.save(proposal)
    Result.Proposed(proposal)
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    // Id only: the request is personal data and stays out of the logs.
    logger.error("Could not store proposal {}", proposal.id.value, e)
    Result.NotSaved
  }

  private fun ProposeOrderCommand.isWithin(window: Duration): Boolean =
    Duration.between(requestedAt, clock.instant()) < window

  companion object {
    const val MAX_ATTEMPTS = 3
    val MENU_WINDOW: Duration = Duration.ofSeconds(5)
    val RETRY_WINDOW: Duration = Duration.ofSeconds(10)

    private val logger = LoggerFactory.getLogger(ProposeOrderUseCase::class.java)
  }
}
