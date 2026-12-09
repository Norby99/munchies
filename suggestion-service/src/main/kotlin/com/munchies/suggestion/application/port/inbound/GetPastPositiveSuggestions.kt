package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.domain.model.PastPositiveSuggestion

/**
 * Use case: a user reads the suggestions they rated positively at one restaurant.
 *
 * The input is two ids, so the use case takes them directly instead of a command.
 */
interface GetPastPositiveSuggestions {
  /**
   * The past positive suggestions of [userId] at [restaurantId], newest first, one per item; empty
   * when the user has none there.
   */
  fun execute(userId: String, restaurantId: String): List<PastPositiveSuggestion>
}
