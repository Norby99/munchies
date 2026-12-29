package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.application.RestaurantService
import com.munchies.restaurant.application.usecase.restaurant.CreateRestaurantResult
import com.munchies.restaurant.application.usecase.restaurant.DeleteRestaurantResult
import com.munchies.restaurant.application.usecase.restaurant.GetCapacityPolicyCommand
import com.munchies.restaurant.application.usecase.restaurant.GetCapacityPolicyResult
import com.munchies.restaurant.application.usecase.restaurant.GetManagerRestaurantsCommand
import com.munchies.restaurant.application.usecase.restaurant.GetManagerRestaurantsResult
import com.munchies.restaurant.application.usecase.restaurant.GetRestaurantCommand
import com.munchies.restaurant.application.usecase.restaurant.GetRestaurantLocationCommand
import com.munchies.restaurant.application.usecase.restaurant.GetRestaurantLocationResult
import com.munchies.restaurant.application.usecase.restaurant.GetRestaurantResult
import com.munchies.restaurant.application.usecase.restaurant.SearchRestaurantsCommand
import com.munchies.restaurant.application.usecase.restaurant.SearchRestaurantsResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateCapacityPolicyResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateRestaurantLocationResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateRestaurantResult
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ConflictException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.NotFoundException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.UnauthorizedException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ValidationException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.*
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.toResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.CreateRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.CreateRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.DeleteRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.DeleteRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetCapacityPolicyResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetManagerRestaurantsResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantLocationResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCapacityPolicyRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCapacityPolicyResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantLocationRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantLocationResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.web.config.RestaurantServiceConfig
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Delete
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Put
import io.micronaut.http.annotation.QueryValue
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse

@Controller("/restaurants")
class RestaurantController(private val restaurantService: RestaurantService) {

  @Post
  @Operation(
    summary = "Create a restaurant",
    description = "Creates a restaurant owned by a manager.",
  )
  @ApiResponse(responseCode = "201", description = "Restaurant created")
  @ApiResponse(responseCode = "409", description = "The name is already in use")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun createRestaurant(
    @Body request: CreateRestaurantRequest,
  ): HttpResponse<CreateRestaurantResponse> {
    val command = request.toCommand()
    return when (val result = restaurantService.createRestaurant(command)) {
      is CreateRestaurantResult.Success -> HttpResponse.created(result.toResponse())
      is CreateRestaurantResult.InvalidRestaurant -> throw ValidationException(result.error)
      CreateRestaurantResult.NameAlreadyExists -> throw ConflictException("Name already exists")
    }
  }

  /**
   * Customer search by name or address; `q` missing or blank lists every restaurant. With `lat` and
   * `lng`, only those within `radiusKm`, nearest first. With `cuisine` (names separated by commas),
   * only those with at least one of them. See [SearchRestaurantsCommand].
   *
   * The numbers are read as text because Micronaut turns an unreadable optional number into a
   * missing one, which would silently search everywhere.
   */
  @Get("/")
  @Operation(
    summary = "Search restaurants",
    description = "Searches by name or address, listing every restaurant without a query. " +
      "With a position, returns only those within the radius, nearest first. " +
      "With cuisines, only those offering at least one.",
  )
  @ApiResponse(responseCode = "200", description = "Matching restaurants")
  @ApiResponse(responseCode = "422", description = "A search parameter is not valid")
  suspend fun searchRestaurants(
    @QueryValue(RestaurantServiceConfig.SEARCH_QUERY_PARAM) q: String?,
    @QueryValue(RestaurantServiceConfig.LAT_QUERY_PARAM) lat: String?,
    @QueryValue(RestaurantServiceConfig.LNG_QUERY_PARAM) lng: String?,
    @QueryValue(RestaurantServiceConfig.RADIUS_KM_QUERY_PARAM) radiusKm: String?,
    @QueryValue(RestaurantServiceConfig.CUISINE_QUERY_PARAM) cuisine: String?,
  ): HttpResponse<SearchRestaurantsResponse> {
    val command = SearchRestaurantsCommand(
      query = q.orEmpty(),
      lat = numberOrNull(RestaurantServiceConfig.LAT_QUERY_PARAM, lat),
      lng = numberOrNull(RestaurantServiceConfig.LNG_QUERY_PARAM, lng),
      radiusKm = numberOrNull(RestaurantServiceConfig.RADIUS_KM_QUERY_PARAM, radiusKm),
      cuisines = cuisine?.takeIf { it.isNotBlank() }?.split(',')?.map { it.trim() }.orEmpty(),
    )
    return when (val result = restaurantService.searchRestaurants(command)) {
      is SearchRestaurantsResult.Success -> HttpResponse.ok(result.toResponse())
      is SearchRestaurantsResult.ValidationError -> throw ValidationException(result.error)
    }
  }

  @Get("/{restaurantId}")
  @Operation(
    summary = "Get restaurant by id",
    description = "Retrieves a restaurant by its identifier.",
  )
  @ApiResponse(responseCode = "200", description = "Restaurant found")
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun getRestaurant(
    @PathVariable restaurantId: String,
  ): HttpResponse<GetRestaurantResponse> {
    val command = GetRestaurantCommand(restaurantId)
    return when (val result = restaurantService.getRestaurant(command)) {
      is GetRestaurantResult.Success -> HttpResponse.ok(result.toResponse())
      is GetRestaurantResult.InvalidRestaurant -> throw ValidationException(result.error)
      GetRestaurantResult.NotFound -> throw NotFoundException("Restaurant not found")
    }
  }

  @Get(RestaurantServiceConfig.GET_MANAGER_RESTAURANTS_PATH)
  @Operation(
    summary = "List the restaurants of a manager",
    description = "Lists the restaurants owned by a manager.",
  )
  @ApiResponse(responseCode = "200", description = "Restaurants of the manager")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun getManagerRestaurants(
    @PathVariable managerId: String,
  ): HttpResponse<GetManagerRestaurantsResponse> {
    val command = GetManagerRestaurantsCommand(managerId)
    return when (val result = restaurantService.getManagerRestaurants(command)) {
      is GetManagerRestaurantsResult.Success -> HttpResponse.ok(result.toResponse())
      is GetManagerRestaurantsResult.ValidationError -> throw ValidationException(result.error)
    }
  }

  @Put("/{restaurantId}")
  @Operation(
    summary = "Update a restaurant",
    description = "Updates the details of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Restaurant updated")
  @ApiResponse(
    responseCode = "401",
    description = "The caller is not allowed to update the restaurant",
  )
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "409", description = "The name is already in use")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateRestaurant(
    @PathVariable restaurantId: String,
    @Body request: UpdateRestaurantRequest,
  ): HttpResponse<UpdateRestaurantResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = restaurantService.updateRestaurant(command)) {
      is UpdateRestaurantResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateRestaurantResult.InvalidRestaurant -> throw ValidationException(result.error)
      is UpdateRestaurantResult.NotFound -> throw NotFoundException("Restaurant not found")
      is UpdateRestaurantResult.Unauthorized ->
        throw UnauthorizedException("Unauthorized to update restaurant")
      is UpdateRestaurantResult.NameAlreadyExists -> throw ConflictException("Name already exists")
    }
  }

  @Delete("/{restaurantId}")
  @Operation(
    summary = "Delete a restaurant",
    description = "Deletes a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Restaurant deleted")
  @ApiResponse(
    responseCode = "401",
    description = "The caller is not allowed to delete the restaurant",
  )
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun deleteRestaurant(
    @PathVariable restaurantId: String,
    @Body request: DeleteRestaurantRequest,
  ): HttpResponse<DeleteRestaurantResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = restaurantService.deleteRestaurant(command)) {
      is DeleteRestaurantResult.Success -> HttpResponse.ok(result.toResponse())
      is DeleteRestaurantResult.InvalidRestaurant -> throw ValidationException(result.error)
      DeleteRestaurantResult.NotFound -> throw NotFoundException("Restaurant not found")
      DeleteRestaurantResult.Unauthorized -> throw UnauthorizedException(
        "Unauthorized to delete restaurant",
      )
    }
  }

  @Get("/{restaurantId}/capacity-policy")
  @Operation(
    summary = "Get the capacity policy",
    description = "Retrieves the opening hours, slots and capacity of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Capacity policy found")
  @ApiResponse(
    responseCode = "404",
    description = "Restaurant not found or capacity policy not configured",
  )
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun getCapacityPolicy(
    @PathVariable restaurantId: String,
  ): HttpResponse<GetCapacityPolicyResponse> {
    val command = GetCapacityPolicyCommand(restaurantId)
    return when (val result = restaurantService.getCapacityPolicy(command)) {
      is GetCapacityPolicyResult.Success -> HttpResponse.ok(result.toResponse())
      is GetCapacityPolicyResult.InvalidRestaurant -> throw ValidationException(result.error)
      GetCapacityPolicyResult.RestaurantNotFound -> throw NotFoundException("Restaurant not found")
      GetCapacityPolicyResult.NotConfigured ->
        throw NotFoundException("Capacity policy not configured")
    }
  }

  @Put("/{restaurantId}/capacity-policy")
  @Operation(
    summary = "Set the capacity policy",
    description = "Sets the opening hours, slots and capacity of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Capacity policy updated")
  @ApiResponse(
    responseCode = "401",
    description = "The caller is not allowed to update the capacity policy",
  )
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateCapacityPolicy(
    @PathVariable restaurantId: String,
    @Body request: UpdateCapacityPolicyRequest,
  ): HttpResponse<UpdateCapacityPolicyResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = restaurantService.updateCapacityPolicy(command)) {
      is UpdateCapacityPolicyResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateCapacityPolicyResult.InvalidRestaurant -> throw ValidationException(result.error)
      is UpdateCapacityPolicyResult.InvalidPolicy -> throw ValidationException(result.error)
      UpdateCapacityPolicyResult.NotFound -> throw NotFoundException("Restaurant not found")
      UpdateCapacityPolicyResult.Unauthorized ->
        throw UnauthorizedException("Unauthorized to update capacity policy")
    }
  }

  @Get("/{restaurantId}/location")
  @Operation(
    summary = "Get the location",
    description = "Retrieves the geographic position of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Location found")
  @ApiResponse(
    responseCode = "404",
    description = "Restaurant not found or location not configured",
  )
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun getRestaurantLocation(
    @PathVariable restaurantId: String,
  ): HttpResponse<GetRestaurantLocationResponse> {
    val command = GetRestaurantLocationCommand(restaurantId)
    return when (val result = restaurantService.getRestaurantLocation(command)) {
      is GetRestaurantLocationResult.Success -> HttpResponse.ok(result.toResponse())
      is GetRestaurantLocationResult.InvalidRestaurant -> throw ValidationException(result.error)
      GetRestaurantLocationResult.RestaurantNotFound ->
        throw NotFoundException("Restaurant not found")
      GetRestaurantLocationResult.NotConfigured ->
        throw NotFoundException("Restaurant location not configured")
    }
  }

  @Put("/{restaurantId}/location")
  @Operation(
    summary = "Set the location",
    description = "Sets the geographic position of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Location updated")
  @ApiResponse(
    responseCode = "401",
    description = "The caller is not allowed to update the location",
  )
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateRestaurantLocation(
    @PathVariable restaurantId: String,
    @Body request: UpdateRestaurantLocationRequest,
  ): HttpResponse<UpdateRestaurantLocationResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = restaurantService.updateRestaurantLocation(command)) {
      is UpdateRestaurantLocationResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateRestaurantLocationResult.InvalidRestaurant -> throw ValidationException(result.error)
      is UpdateRestaurantLocationResult.InvalidLocation -> throw ValidationException(result.error)
      UpdateRestaurantLocationResult.NotFound -> throw NotFoundException("Restaurant not found")
      UpdateRestaurantLocationResult.Unauthorized ->
        throw UnauthorizedException("Unauthorized to update restaurant location")
    }
  }
}

/** The number in [value], or null when the parameter [name] is missing. */
private fun numberOrNull(name: String, value: String?): Double? = value?.let {
  it.toDoubleOrNull() ?: throw ValidationException("$name must be a number")
}
