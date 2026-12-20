package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.github.benmanes.caffeine.cache.Cache
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters

/**
 * Caches [delegate]'s menus by restaurant id, so repeated requests (and the retries of
 * [com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase]) do not
 * repeat the N+1 calls to restaurant-service.
 *
 * Only [Success] is cached: `RestaurantNotFound` and `Unavailable` always reach the delegate, so a
 * restaurant created a moment ago or a restaurant-service outage is never remembered. There are no
 * menu-change events by design, so a changed menu is served stale until the entry's TTL expires.
 */
class CachingRestaurantMenuProvider(
  private val delegate: RestaurantMenuProvider,
  private val cache: Cache<String, List<MenuItem>>,
  private val counters: CacheCounters,
) : RestaurantMenuProvider {

  override fun getMenu(restaurantId: RestaurantId): MenuResult {
    cache.getIfPresent(restaurantId.value)?.let {
      counters.hit()
      return Success(it)
    }
    counters.miss()
    return delegate.getMenu(restaurantId).also {
      if (it is Success) cache.put(restaurantId.value, it.items)
    }
  }

  companion object {
    const val CACHE_NAME = "menu"
  }
}
