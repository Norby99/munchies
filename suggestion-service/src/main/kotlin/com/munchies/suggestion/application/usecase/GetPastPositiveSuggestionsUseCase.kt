package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.GetPastPositiveSuggestions
import com.munchies.suggestion.domain.model.PastPositiveSuggestion
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionRepository

/**
 * Reads the user's latest records at the restaurant and keeps their positive items (see
 * [PastPositiveSuggestion.fromHistory]).
 *
 * Only the [historyLimit] most recent records are read, so the cost stays flat however long the
 * history grows; older likes fall out of the list.
 */
class GetPastPositiveSuggestionsUseCase(
  val repository: SuggestionRepository,
  private val historyLimit: Int = DEFAULT_HISTORY_LIMIT,
) : GetPastPositiveSuggestions {

  override fun execute(userId: String, restaurantId: String): List<PastPositiveSuggestion> =
    PastPositiveSuggestion.fromHistory(
      repository.findByUserAndRestaurant(UserId(userId), RestaurantId(restaurantId), historyLimit),
    )

  companion object {
    /** How many of the user's latest records at a restaurant are searched for positive items. */
    const val DEFAULT_HISTORY_LIMIT = 50
  }
}
