package com.munchies.restaurant.application

import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesResult
import com.munchies.restaurant.application.usecase.restaurant.RestaurantUseCases
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesResult
import jakarta.inject.Singleton

/**
 * Application service for the cuisines of a restaurant. Kept apart from [RestaurantService], like
 * [RestaurantDeliveryZonesService], so that adding them does not widen the restaurant service
 * every existing caller and test double depends on.
 */
interface RestaurantCuisinesService {
  suspend fun getCuisines(command: GetCuisinesCommand): GetCuisinesResult
  suspend fun updateCuisines(command: UpdateCuisinesCommand): UpdateCuisinesResult
}

@Singleton
internal class RestaurantCuisinesApplicationService(
  private val restaurantUseCases: RestaurantUseCases,
) : RestaurantCuisinesService {

  override suspend fun getCuisines(command: GetCuisinesCommand): GetCuisinesResult {
    return restaurantUseCases.getCuisines(command)
  }

  override suspend fun updateCuisines(command: UpdateCuisinesCommand): UpdateCuisinesResult {
    return restaurantUseCases.updateCuisines(command)
  }
}
