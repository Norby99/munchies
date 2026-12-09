package com.munchies.suggestion.domain.port

import com.munchies.commons.Repository
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserId

/**
 * Outbound port storing the [SuggestionRecord] of every suggestion request: the history the
 * service learns from. Implemented by a MongoDB adapter in the service's own database.
 */
interface SuggestionRepository : Repository<SuggestionRequestId, SuggestionRecord> {
  /** The most recent records of [userId], newest first, at most [limit] of them. */
  fun findByUser(userId: UserId, limit: Int): List<SuggestionRecord>

  /**
   * The most recent records of [userId] for [restaurantId], newest first, at most [limit] of them.
   * The source of the user's past positive suggestions at that restaurant.
   */
  fun findByUserAndRestaurant(
    userId: UserId,
    restaurantId: RestaurantId,
    limit: Int,
  ): List<SuggestionRecord>
}
