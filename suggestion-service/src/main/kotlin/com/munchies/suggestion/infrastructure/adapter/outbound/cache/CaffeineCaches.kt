package com.munchies.suggestion.infrastructure.adapter.outbound.cache

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import com.github.benmanes.caffeine.cache.Ticker
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties.CacheSettings

/** Builds the Caffeine caches behind the caching decorators. */
object CaffeineCaches {
  /**
   * A cache whose entries expire [CacheSettings.ttl] after being written and that holds at most
   * [CacheSettings.maxSize] entries. [ticker] is the clock used for expiry; tests pass a fake one.
   */
  fun <K : Any, V : Any> build(
    settings: CacheSettings,
    ticker: Ticker = Ticker.systemTicker(),
  ): Cache<K, V> = Caffeine.newBuilder()
    .expireAfterWrite(settings.ttl)
    .maximumSize(settings.maxSize)
    .ticker(ticker)
    .build()
}
