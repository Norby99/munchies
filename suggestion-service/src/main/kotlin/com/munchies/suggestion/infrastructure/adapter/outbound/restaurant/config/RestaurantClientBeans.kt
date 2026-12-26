package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.config

import com.munchies.restaurant.infrastructure.adapter.dto.CategoryDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuItemDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuSummaryDto
import com.munchies.restaurant.infrastructure.adapter.dto.RestaurantDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityType
import com.munchies.restaurant.infrastructure.adapter.dto.VariationDto
import com.munchies.restaurant.infrastructure.adapter.dto.VariationOptionDto
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CaffeineCaches
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.CachingRestaurantMenuProvider
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.RestaurantFinderAdapter
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.RestaurantMenuProviderAdapter
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantClient
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantMenuClient
import io.micrometer.core.instrument.MeterRegistry
import io.micronaut.context.annotation.Factory
import io.micronaut.serde.annotation.SerdeImport
import jakarta.inject.Singleton

/**
 * Wires the restaurant-service adapter. The [SerdeImport]s let Micronaut Serde deserialize the
 * restaurant-shared response classes, which are kotlinx-serializable but not `@Serdeable`.
 */
@SerdeImport(GetRestaurantMenusResponse::class)
@SerdeImport(GetMenuResponse::class)
@SerdeImport(MenuSummaryDto::class)
@SerdeImport(MenuDto::class)
@SerdeImport(CategoryDto::class)
@SerdeImport(MenuItemDto::class)
@SerdeImport(VariationDto::class)
@SerdeImport(VariationOptionDto::class)
@SerdeImport(ValidityDto::class)
@SerdeImport(ValidityType::class)
@SerdeImport(SearchRestaurantsResponse::class)
@SerdeImport(GetRestaurantResponse::class)
@SerdeImport(RestaurantDto::class)
@Factory
class RestaurantClientBeans {
  @Singleton
  fun getRestaurantFinder(client: RestaurantClient): RestaurantFinder =
    RestaurantFinderAdapter(client)

  /** The restaurant-service adapter, behind a menu cache unless `suggestion.cache.menu.enabled` is false. */
  @Singleton
  fun getRestaurantMenuProvider(
    client: RestaurantMenuClient,
    cacheProperties: SuggestionCacheProperties,
    meterRegistry: MeterRegistry,
  ): RestaurantMenuProvider {
    val adapter = RestaurantMenuProviderAdapter(client)
    val settings = cacheProperties.menu
    if (!settings.enabled) return adapter
    return CachingRestaurantMenuProvider(
      delegate = adapter,
      cache = CaffeineCaches.build(settings),
      counters = CacheCounters(meterRegistry, CachingRestaurantMenuProvider.CACHE_NAME),
    )
  }
}
