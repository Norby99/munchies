package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.config

import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.CachingRestaurantMenuProvider
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.RestaurantMenuProviderAdapter
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantMenuClient
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.micronaut.context.ApplicationContext
import java.time.Duration
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class RestaurantClientBeansTest {
  private val client = mock<RestaurantMenuClient>()
  private val registry = SimpleMeterRegistry()

  @Test
  fun `the adapter is wrapped in the menu cache by default`() {
    val provider =
      RestaurantClientBeans().getRestaurantMenuProvider(
        client,
        SuggestionCacheProperties(),
        registry,
      )

    provider.shouldBeInstanceOf<CachingRestaurantMenuProvider>()
  }

  @Test
  fun `the bare adapter is used when the menu cache is disabled`() {
    val props = SuggestionCacheProperties().apply { menu.enabled = false }

    val provider = RestaurantClientBeans().getRestaurantMenuProvider(client, props, registry)

    provider.shouldBeInstanceOf<RestaurantMenuProviderAdapter>()
  }

  @Test
  fun `menu cache properties are bound from the suggestion cache block`() {
    val config = mapOf(
      "suggestion.cache.menu.enabled" to false,
      "suggestion.cache.menu.ttl" to "30s",
      "suggestion.cache.menu.max-size" to 7,
    )

    ApplicationContext.run(config).use { ctx ->
      val menu = ctx.getBean(SuggestionCacheProperties::class.java).menu
      menu.enabled shouldBe false
      menu.ttl shouldBe Duration.ofSeconds(30)
      menu.maxSize shouldBe 7L
    }
  }
}
