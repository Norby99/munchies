package com.munchies.restaurant.infrastructure.adapter.inbound.http.config

import com.munchies.restaurant.infrastructure.adapter.inbound.http.CategoryController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.MenuController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.MenuItemController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.RestaurantController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.RestaurantCuisinesController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.RestaurantDeliveryZonesController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.RestaurantKitchenController
import com.munchies.restaurant.infrastructure.adapter.inbound.http.RestaurantTablesController
import io.micronaut.openapi.annotation.OpenAPIInclude
import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.info.Info

@OpenAPIDefinition(
  info =
  Info(
    title = "Munchies Restaurant Service API",
    version = "1.0",
  ),
)
@OpenAPIInclude(
  classes = [
    CategoryController::class,
    MenuController::class,
    MenuItemController::class,
    RestaurantController::class,
    RestaurantCuisinesController::class,
    RestaurantDeliveryZonesController::class,
    RestaurantKitchenController::class,
    RestaurantTablesController::class,
  ],
)
object OpenAPI
