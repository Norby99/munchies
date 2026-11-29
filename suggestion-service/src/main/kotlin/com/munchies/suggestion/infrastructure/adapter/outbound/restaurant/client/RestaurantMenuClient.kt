package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client

import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.web.config.MenuServiceConfig
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.client.annotation.Client

/**
 * Declarative HTTP client for restaurant-service's menu endpoints. The base URL is resolved from
 * `micronaut.http.services.restaurant-service.url`.
 *
 * Return types are nullable because Micronaut's declarative client returns `null` on a 404 for
 * blocking, non-[io.micronaut.http.HttpResponse] return types; other error statuses are thrown as
 * [io.micronaut.http.client.exceptions.HttpClientResponseException].
 */
@Client(id = MenuServiceConfig.SERVICE_NAME, path = MenuServiceConfig.SERVICE_PATH)
interface RestaurantMenuClient {

  @Get(MenuServiceConfig.GET_RESTAURANT_MENUS_PATH)
  fun getRestaurantMenus(@PathVariable restaurantId: String): GetRestaurantMenusResponse?

  @Get(MenuServiceConfig.GET_MENU_PATH)
  fun getMenu(@PathVariable restaurantId: String, @PathVariable menuId: String): GetMenuResponse?
}
