package com.munchies.suggestion.infrastructure.adapter.outbound.cache

import io.micronaut.context.annotation.ConfigurationProperties
import java.time.Duration

/**
 * Cache settings bound from the `suggestion.cache` block of `application.yml`.
 *
 * Caches are in-memory and per replica: a restart or a new replica starts cold, and there is no
 * cross-replica invalidation. Entries only leave by TTL or by size eviction.
 */
@ConfigurationProperties("suggestion.cache")
class SuggestionCacheProperties {
  var menu: Menu = Menu()

  /** Menus of restaurant-service, keyed by restaurant id. */
  @ConfigurationProperties("menu")
  class Menu : CacheSettings {
    override var enabled: Boolean = true
    override var ttl: Duration = DEFAULT_MENU_TTL
    override var maxSize: Long = DEFAULT_MENU_MAX_SIZE
  }

  /** What every cache needs: an on/off switch, how long an entry lives, and how many entries fit. */
  interface CacheSettings {
    val enabled: Boolean
    val ttl: Duration
    val maxSize: Long
  }

  companion object {
    val DEFAULT_MENU_TTL: Duration = Duration.ofMinutes(5)
    const val DEFAULT_MENU_MAX_SIZE = 500L
  }
}
