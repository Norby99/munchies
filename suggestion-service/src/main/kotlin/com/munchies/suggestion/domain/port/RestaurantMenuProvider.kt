package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.RestaurantId

/**
 * Outbound port resolving the full menu of a restaurant, flattened into a single list of items.
 * Implemented by an adapter calling restaurant-service.
 */
interface RestaurantMenuProvider {
  fun getMenu(restaurantId: RestaurantId): MenuResult

  sealed interface MenuResult {
    companion object {
      data class Success(val items: List<MenuItem>) : MenuResult

      /** The restaurant does not exist or exposes no menu. Retrying will not help. */
      data object RestaurantNotFound : MenuResult

      /** restaurant-service could not be reached or answered with an error. May be transient. */
      data object Unavailable : MenuResult
    }
  }
}
