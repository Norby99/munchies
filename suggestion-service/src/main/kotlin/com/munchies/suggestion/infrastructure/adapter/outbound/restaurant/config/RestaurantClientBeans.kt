package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.config

import com.munchies.restaurant.infrastructure.adapter.dto.CategoryDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuItemDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuSummaryDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityType
import com.munchies.restaurant.infrastructure.adapter.dto.VariationDto
import com.munchies.restaurant.infrastructure.adapter.dto.VariationOptionDto
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.RestaurantMenuProviderAdapter
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantMenuClient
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
@Factory
class RestaurantClientBeans {
  @Singleton
  fun getRestaurantMenuProvider(client: RestaurantMenuClient): RestaurantMenuProvider =
    RestaurantMenuProviderAdapter(client)
}
