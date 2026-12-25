package com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper

import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesResult
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetCuisinesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesResponse

fun List<Cuisine>.toNames(): Array<String> = map { it.name }.toTypedArray()

fun GetCuisinesResult.Success.toResponse(): GetCuisinesResponse =
  GetCuisinesResponse(cuisines.toNames())

fun UpdateCuisinesRequest.toCommand(restaurantId: String): UpdateCuisinesCommand =
  UpdateCuisinesCommand(
    managerId = managerId,
    restaurantId = restaurantId,
    cuisines = cuisines.toList(),
  )

fun UpdateCuisinesResult.Success.toResponse(): UpdateCuisinesResponse =
  UpdateCuisinesResponse(cuisines.toNames())
