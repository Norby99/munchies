package com.munchies.suggestion.infrastructure.adapter.outbound.cache

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry

/**
 * Hit and miss counters of one cache, exported as `suggestion.cache.requests` tagged with
 * `cache=<cacheName>` and `result=hit|miss` (Prometheus: `suggestion_cache_requests_total`).
 * The hit rate is `hit / (hit + miss)`.
 */
class CacheCounters(registry: MeterRegistry, cacheName: String) {
  private val hits: Counter = counter(registry, cacheName, "hit")
  private val misses: Counter = counter(registry, cacheName, "miss")

  fun hit() = hits.increment()

  fun miss() = misses.increment()

  private fun counter(registry: MeterRegistry, cacheName: String, result: String): Counter =
    Counter.builder(METER_NAME)
      .description("Lookups in the suggestion-service caches")
      .tag("cache", cacheName)
      .tag("result", result)
      .register(registry)

  companion object {
    const val METER_NAME = "suggestion.cache.requests"
  }
}
