package com.munchies.suggestion.infrastructure.adapter.outbound.cache

import com.github.benmanes.caffeine.cache.Ticker
import java.time.Duration

/** A Caffeine clock that only moves when told to, so TTL expiry can be tested without sleeping. */
class FakeTicker : Ticker {
  private var nanos = 0L

  override fun read(): Long = nanos

  fun advance(duration: Duration) {
    nanos += duration.toNanos()
  }
}
