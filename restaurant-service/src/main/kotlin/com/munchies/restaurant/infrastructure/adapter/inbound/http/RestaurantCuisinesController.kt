package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.application.RestaurantCuisinesService
import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesResult
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.NotFoundException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.UnauthorizedException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ValidationException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.toCommand
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.toResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetCuisinesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesResponse
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Put
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse

/**
 * What a restaurant cooks, under `/restaurants/{restaurantId}/cuisines`. Replaced as a whole by the
 * restaurant's manager; it is not part of the restaurant's details, so that a client that does not
 * know about cuisines cannot erase them by updating those.
 */
@Controller("/restaurants")
class RestaurantCuisinesController(
  private val cuisinesService: RestaurantCuisinesService,
) {

  @Get("/{restaurantId}/cuisines")
  @Operation(
    summary = "Get the cuisines",
    description = "Retrieves the cuisines of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Cuisines of the restaurant")
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun getCuisines(@PathVariable restaurantId: String): HttpResponse<GetCuisinesResponse> {
    val command = GetCuisinesCommand(restaurantId)
    return when (val result = cuisinesService.getCuisines(command)) {
      is GetCuisinesResult.Success -> HttpResponse.ok(result.toResponse())
      is GetCuisinesResult.InvalidRestaurant -> throw ValidationException(result.error)
      GetCuisinesResult.RestaurantNotFound -> throw NotFoundException("Restaurant not found")
    }
  }

  @Put("/{restaurantId}/cuisines")
  @Operation(
    summary = "Replace the cuisines",
    description = "Replaces all the cuisines of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Cuisines updated")
  @ApiResponse(
    responseCode = "401",
    description = "The caller is not allowed to update the cuisines",
  )
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateCuisines(
    @PathVariable restaurantId: String,
    @Body request: UpdateCuisinesRequest,
  ): HttpResponse<UpdateCuisinesResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = cuisinesService.updateCuisines(command)) {
      is UpdateCuisinesResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateCuisinesResult.InvalidRestaurant -> throw ValidationException(result.error)
      is UpdateCuisinesResult.InvalidCuisines -> throw ValidationException(result.error)
      UpdateCuisinesResult.NotFound -> throw NotFoundException("Restaurant not found")
      UpdateCuisinesResult.Unauthorized ->
        throw UnauthorizedException("Unauthorized to update cuisines")
    }
  }
}
