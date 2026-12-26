package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CaffeineCaches
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.FakeTicker
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.count
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import java.time.Duration
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doReturnConsecutively
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class CachingSuggestionEngineTest {

  private val ticker = FakeTicker()
  private val registry = SimpleMeterRegistry()
  private val settings = SuggestionCacheProperties.Response().apply { ttl = Duration.ofMinutes(10) }

  private val response = SuggestionResponse(
    rationale = "test",
    confidence = SuggestionConfidence.HIGH,
    suggestedMenuItems = listOf(),
  )

  private fun request(vararg preferences: String) = SuggestionRequest(
    user = SuggestionRequestId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    menu = listOf(MenuItem(MenuItemId("item-1"), "Pizza", "Cheese pizza", 9.99)),
    userPreferences = preferences.map { UserPreference(it) },
  )

  private fun caching(delegate: SuggestionEngine) = CachingSuggestionEngine(
    delegate = delegate,
    namespace = SuggestionCacheKey.namespace("gemini", "gemini-2.5-flash", "v1"),
    cache = CaffeineCaches.build(settings, ticker),
    counters = CacheCounters(registry, CachingSuggestionEngine.CACHE_NAME),
  )

  @Test
  fun `an identical request is served from the cache`() {
    val delegate: SuggestionEngine = mock {
      on { suggest(any()) } doReturn SuggestionSuccess(response)
    }
    val engine = caching(delegate)

    engine.suggest(request("vegan")) shouldBe SuggestionSuccess(response)
    engine.suggest(request("vegan")) shouldBe SuggestionSuccess(response)

    verify(delegate, times(1)).suggest(any())
    registry.count("response", "miss") shouldBe 1.0
    registry.count("response", "hit") shouldBe 1.0
  }

  @Test
  fun `equivalent preferences share an entry`() {
    val delegate: SuggestionEngine = mock {
      on { suggest(any()) } doReturn SuggestionSuccess(response)
    }
    val engine = caching(delegate)

    engine.suggest(request("vegan", "spicy"))
    engine.suggest(request(" Spicy", "VEGAN "))

    verify(delegate, times(1)).suggest(any())
  }

  @Test
  fun `different preferences reach the model`() {
    val delegate: SuggestionEngine = mock {
      on { suggest(any()) } doReturn SuggestionSuccess(response)
    }
    val engine = caching(delegate)

    engine.suggest(request("vegan"))
    engine.suggest(request("spicy"))

    verify(delegate, times(2)).suggest(any())
  }

  @Test
  fun `failures are never cached`() {
    val delegate: SuggestionEngine = mock {
      on { suggest(any()) } doReturnConsecutively listOf(
        EmptySuggestion,
        MalformedSuggestion,
        TimeoutSuggestion,
        SuggestionSuccess(response),
      )
    }
    val engine = caching(delegate)

    engine.suggest(request("vegan")) shouldBe EmptySuggestion
    engine.suggest(request("vegan")) shouldBe MalformedSuggestion
    engine.suggest(request("vegan")) shouldBe TimeoutSuggestion
    engine.suggest(request("vegan")) shouldBe SuggestionSuccess(response)

    verify(delegate, times(4)).suggest(any())
    registry.count("response", "hit") shouldBe 0.0
  }

  @Test
  fun `an entry expires after the ttl`() {
    val delegate: SuggestionEngine = mock {
      on { suggest(any()) } doReturn SuggestionSuccess(response)
    }
    val engine = caching(delegate)

    engine.suggest(request("vegan"))
    ticker.advance(Duration.ofMinutes(9))
    engine.suggest(request("vegan"))
    verify(delegate, times(1)).suggest(any())

    ticker.advance(Duration.ofMinutes(2))
    engine.suggest(request("vegan"))
    verify(delegate, times(2)).suggest(any())
  }

  @Test
  fun `reports the delegate's engine descriptor`() {
    val descriptor = EngineDescriptor("gemini", "gemini-2.5-flash", "v1")
    val delegate = mock<SuggestionEngine> { on { this.descriptor } doReturn descriptor }

    caching(delegate).descriptor shouldBe descriptor
  }
}
