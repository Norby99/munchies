package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase
import com.munchies.suggestion.application.usecase.SuggestMenuItemUseCase
import com.munchies.suggestion.domain.model.Availability
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionRepository
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CaffeineCaches
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.FakeTicker
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.count
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doReturnConsecutively
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class CachingRestaurantMenuProviderTest {

  private val restaurant = RestaurantId("restaurant-1")
  private val menu = listOf(
    MenuItem(id = MenuItemId("item-1"), name = "Salad", description = "Green", price = 7.5),
  )
  private val ticker = FakeTicker()
  private val registry = SimpleMeterRegistry()
  private val settings = SuggestionCacheProperties.Menu().apply { ttl = Duration.ofMinutes(5) }

  private fun caching(delegate: RestaurantMenuProvider) = CachingRestaurantMenuProvider(
    delegate = delegate,
    cache = CaffeineCaches.build(settings, ticker),
    counters = CacheCounters(registry, CachingRestaurantMenuProvider.CACHE_NAME),
  )

  @Test
  fun `a second lookup is served from the cache`() {
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(restaurant) } doReturn Success(menu)
    }
    val provider = caching(delegate)

    provider.getMenu(restaurant) shouldBe Success(menu)
    provider.getMenu(restaurant) shouldBe Success(menu)

    verify(delegate, times(1)).getMenu(restaurant)
    registry.count("menu", "miss") shouldBe 1.0
    registry.count("menu", "hit") shouldBe 1.0
  }

  @Test
  fun `a cached menu still opens and closes on time`() {
    val lunch = Availability.Hours(LocalTime.of(12, 0), LocalTime.of(14, 0))
    val delegate: RestaurantMenuProvider = mock {
      on {
        getMenu(
          restaurant,
        )
      } doReturn Success(menu.map { it.copy(availability = listOf(lunch)) })
    }
    val provider = caching(delegate)
    fun availableAt(time: String) = (provider.getMenu(restaurant) as Success).items.single()
      .isAvailableAt(LocalDateTime.parse("2026-12-26T$time"))

    availableAt("13:59") shouldBe true
    availableAt("14:01") shouldBe false

    verify(delegate, times(1)).getMenu(restaurant)
  }

  @Test
  fun `menus are cached per restaurant`() {
    val other = RestaurantId("restaurant-2")
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(any()) } doReturn Success(menu)
    }
    val provider = caching(delegate)

    provider.getMenu(restaurant)
    provider.getMenu(other)

    verify(delegate).getMenu(restaurant)
    verify(delegate).getMenu(other)
  }

  @Test
  fun `restaurant not found is not cached`() {
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(restaurant) } doReturnConsecutively listOf(RestaurantNotFound, Success(menu))
    }
    val provider = caching(delegate)

    provider.getMenu(restaurant) shouldBe RestaurantNotFound
    provider.getMenu(restaurant) shouldBe Success(menu)

    verify(delegate, times(2)).getMenu(restaurant)
  }

  @Test
  fun `unavailable is not cached`() {
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(restaurant) } doReturnConsecutively listOf(Unavailable, Success(menu))
    }
    val provider = caching(delegate)

    provider.getMenu(restaurant) shouldBe Unavailable
    provider.getMenu(restaurant) shouldBe Success(menu)

    verify(delegate, times(2)).getMenu(restaurant)
  }

  @Test
  fun `an entry expires after the ttl`() {
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(restaurant) } doReturn Success(menu)
    }
    val provider = caching(delegate)

    provider.getMenu(restaurant)
    ticker.advance(Duration.ofMinutes(4))
    provider.getMenu(restaurant)
    verify(delegate, times(1)).getMenu(restaurant)

    ticker.advance(Duration.ofMinutes(2))
    provider.getMenu(restaurant)
    verify(delegate, times(2)).getMenu(restaurant)
  }

  @Test
  fun `retries of the use case reuse the cached menu`() {
    val delegate: RestaurantMenuProvider = mock {
      on { getMenu(restaurant) } doReturn Success(menu)
    }
    val response = SuggestionResponse("test", SuggestionConfidence.HIGH, listOf())
    val engine: SuggestionEngine = mock {
      on { suggest(any()) } doReturnConsecutively
        listOf(MalformedSuggestion, MalformedSuggestion, SuggestionSuccess(response))
      on { descriptor } doReturn EngineDescriptor("gemini", "gemini-2.5-flash", "v1")
    }
    val useCase = MultipleAttemptSuggestMenuItemUseCase(
      SuggestMenuItemUseCase(engine, caching(delegate), mock<SuggestionRepository>()),
    )

    val result = useCase.execute(
      SuggestMenuItemCommand("user-1", restaurant.value, listOf("vegan")),
    )

    result.shouldBeInstanceOf<SuggestionSuccess>()
    verify(engine, times(3)).suggest(any())
    verify(delegate, times(1)).getMenu(restaurant)
  }
}
