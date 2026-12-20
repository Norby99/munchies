package com.munchies.suggestion.application.usecase

import com.munchies.commons.UUIDEntityId
import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.MenuHash
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.PastPositiveSuggestion
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionRepository
import java.time.Clock
import java.time.Duration
import org.slf4j.LoggerFactory

/**
 * Fetches the restaurant's menu, then asks the engine for a suggestion over it. Menu failures are
 * reported as [SuggestionResult] variants so callers handle a single result type.
 *
 * Every attempt is saved to [repository] as the [SuggestionRecord] of the command's suggestion id.
 * Retries of a request share that id, so the last attempt's save leaves one record per request,
 * with its final outcome. Recording is best effort: a failing [repository] is logged and never
 * changes the result returned to the user.
 *
 * Before calling the engine, the user's past positive suggestions at the restaurant are read from
 * the same [repository] (see [PastPositiveSuggestion.fromHistory]) and the ones still on the menu
 * are passed on as [SuggestionRequest.previouslyLiked], at most [maxPreviouslyLiked] of them.
 * Reading them is best effort too: if it fails, the suggestion is made without them.
 */
class SuggestMenuItemUseCase(
  val engine: SuggestionEngine,
  val menuProvider: RestaurantMenuProvider,
  val repository: SuggestionRepository,
  private val clock: Clock = Clock.systemUTC(),
  private val historyLimit: Int = GetPastPositiveSuggestionsUseCase.DEFAULT_HISTORY_LIMIT,
  private val maxPreviouslyLiked: Int = DEFAULT_MAX_PREVIOUSLY_LIKED,
) : SuggestMenuItem {

  override fun execute(command: SuggestMenuItemCommand): SuggestionResult {
    val restaurantId = RestaurantId(command.restaurantId)
    val menu = menuProvider.getMenu(restaurantId)
    val result = when (menu) {
      is Success -> engine.suggest(
        SuggestionRequest(
          user = UUIDEntityId(command.userId),
          restaurantId = restaurantId,
          menu = menu.items,
          userPreferences = command.userPreferences.map { UserPreference(it) },
          previouslyLiked = previouslyLiked(command, menu.items),
          id = SuggestionRequestId(command.suggestionId),
        ),
      )
      is RestaurantNotFound -> RestaurantNotFoundSuggestion
      is Unavailable -> MenuUnavailableSuggestion
    }
    record(command, (menu as? Success)?.items, result)
    return result
  }

  /**
   * The menu items the user liked in past suggestions at the restaurant, newest first. Items no
   * longer on [menu] are dropped: the engine may only suggest what is on the menu today.
   */
  private fun previouslyLiked(
    command: SuggestMenuItemCommand,
    menu: List<MenuItem>,
  ): List<MenuItem> = try {
    val onMenu = menu.associateBy { it.id }
    PastPositiveSuggestion.fromHistory(
      repository.findByUserAndRestaurant(
        UserId(command.userId),
        RestaurantId(command.restaurantId),
        historyLimit,
      ),
    ).mapNotNull { onMenu[it.itemId] }.take(maxPreviouslyLiked)
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    logger.warn(
      "Could not read the history for suggestion {}: suggesting without it",
      command.suggestionId,
      e,
    )
    emptyList()
  }

  private fun record(
    command: SuggestMenuItemCommand,
    menu: List<MenuItem>?,
    result: SuggestionResult,
  ) {
    try {
      repository.save(
        SuggestionRecord(
          id = SuggestionRequestId(command.suggestionId),
          userId = UserId(command.userId),
          restaurantId = RestaurantId(command.restaurantId),
          preferences = command.userPreferences.map { UserPreference(it) },
          menuHash = menu?.let { MenuHash.of(it) },
          engine = engine.descriptor,
          outcome = result.toOutcome(),
          response = (result as? SuggestionSuccess)?.result,
          attempts = command.attempt,
          latency = latencySince(command),
          createdAt = command.requestedAt,
        ),
      )
    } catch (
      @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
      // Ids only: preferences are personal data and stay out of the logs.
      logger.warn(
        "Could not record suggestion {} (attempt {})",
        command.suggestionId,
        command.attempt,
        e,
      )
    }
  }

  /** Time since the request arrived; never negative, even if the clocks disagree. */
  private fun latencySince(command: SuggestMenuItemCommand): Duration = Duration.between(
    command.requestedAt,
    clock.instant(),
  ).takeUnless { it.isNegative } ?: Duration.ZERO

  private fun SuggestionResult.toOutcome(): SuggestionOutcome = when (this) {
    is SuggestionSuccess -> SuggestionOutcome.SUCCESS
    is EmptySuggestion -> SuggestionOutcome.EMPTY
    is MalformedSuggestion -> SuggestionOutcome.MALFORMED
    is RestaurantNotFoundSuggestion -> SuggestionOutcome.RESTAURANT_NOT_FOUND
    is MenuUnavailableSuggestion -> SuggestionOutcome.MENU_UNAVAILABLE
    // TimeoutSuggestion, and anything the engine adds later, counts as a timeout, as in the controller.
    else -> SuggestionOutcome.TIMEOUT
  }

  companion object {
    /** How many previously liked items reach the prompt at most. */
    const val DEFAULT_MAX_PREVIOUSLY_LIKED = 10

    private val logger = LoggerFactory.getLogger(SuggestMenuItemUseCase::class.java)
  }
}
