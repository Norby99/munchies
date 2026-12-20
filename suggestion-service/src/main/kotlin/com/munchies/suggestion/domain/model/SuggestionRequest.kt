package com.munchies.suggestion.domain.model

import com.munchies.commons.AggregateRoot
import com.munchies.commons.UUIDEntityId

/**
 * A suggestion request for a given restaurant. [menu] holds the restaurant's full menu, resolved
 * through [com.munchies.suggestion.domain.port.RestaurantMenuProvider] before the engine is called.
 *
 * [previouslyLiked] holds the items of [menu] the user rated positively in past suggestions at this
 * restaurant (see [PastPositiveSuggestion]), newest first; empty when there are none. The engine
 * uses them as a signal of the user's taste.
 */
data class SuggestionRequest(
  val user: UUIDEntityId,
  val restaurantId: RestaurantId,
  val menu: List<MenuItem>,
  val userPreferences: List<UserPreference>,
  val previouslyLiked: List<MenuItem> = emptyList(),
  override val id: SuggestionRequestId = SuggestionRequestId(),
) : AggregateRoot<SuggestionRequestId>(id = id)
