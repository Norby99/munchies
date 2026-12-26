package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SearchArea

/** Outbound port finding restaurants to order from. Implemented by calling restaurant-service. */
interface RestaurantFinder {
  /**
   * Restaurants with at least one of [cuisines] (any, if empty), within [area] if given: nearest
   * first with an area, by name without.
   */
  fun search(cuisines: List<String>, area: SearchArea?): FinderResult

  /** The restaurants with these [ids], in the same order. Unknown ids are skipped. */
  fun find(ids: List<RestaurantId>): FinderResult

  sealed interface FinderResult {
    companion object {
      /** Empty when no restaurant matches. */
      data class Found(val restaurants: List<Restaurant>) : FinderResult

      /** The search makes no sense, e.g. an unknown cuisine. Retrying will not help. */
      data object InvalidSearch : FinderResult

      /** restaurant-service could not be reached or answered with an error. May be transient. */
      data object Unavailable : FinderResult
    }
  }
}
