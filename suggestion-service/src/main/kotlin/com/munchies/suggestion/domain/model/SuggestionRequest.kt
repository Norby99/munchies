package com.munchies.suggestion.domain.model

import com.munchies.commons.AggregateRoot
import com.munchies.commons.UUIDEntityId

/**
 * A suggestion request for a given restaurant. [menu] holds the restaurant's full menu, resolved
 * through [com.munchies.suggestion.domain.port.RestaurantMenuProvider] before the engine is called.
 */
data class SuggestionRequest(
  val user: UUIDEntityId,
  val restaurantId: RestaurantId,
  val menu: List<MenuItem>,
  val userPreferences: List<UserPreference>,
  override val id: SuggestionRequestId = SuggestionRequestId(),
) : AggregateRoot<SuggestionRequestId>(id = id)
