package com.munchies.suggestion.infrastructure.adapter.outbound.cache

import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.junit.jupiter.api.Test

class CacheCountersTest {

  @Test
  fun `hits and misses are counted separately and tagged with the cache name`() {
    val registry = SimpleMeterRegistry()
    val counters = CacheCounters(registry, "menu")

    counters.hit()
    counters.miss()
    counters.miss()

    registry.count("menu", "hit") shouldBe 1.0
    registry.count("menu", "miss") shouldBe 2.0
  }

  @Test
  fun `two caches on the same registry do not share counters`() {
    val registry = SimpleMeterRegistry()

    CacheCounters(registry, "menu").hit()
    CacheCounters(registry, "response").miss()

    registry.count("menu", "hit") shouldBe 1.0
    registry.count("menu", "miss") shouldBe 0.0
    registry.count("response", "miss") shouldBe 1.0
  }
}

/** Current value of the `suggestion.cache.requests` counter for [cache] and [result]. */
fun SimpleMeterRegistry.count(cache: String, result: String): Double =
  find(CacheCounters.METER_NAME).tags("cache", cache, "result", result).counter()?.count() ?: 0.0
