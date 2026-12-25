package com.munchies.restaurant.application.usecase.restaurant

import com.munchies.restaurant.application.UseCase
import com.munchies.restaurant.domain.repository.RestaurantRepository
import com.munchies.restaurant.domain.valueobject.RestaurantId
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine

// --- Get Cuisines ---

data class GetCuisinesCommand(
  val restaurantId: String,
)

sealed interface GetCuisinesResult {
  /** [cuisines] is empty until the manager chooses them. */
  data class Success(val cuisines: List<Cuisine>) : GetCuisinesResult
  data class InvalidRestaurant(val error: String) : GetCuisinesResult
  data object RestaurantNotFound : GetCuisinesResult
}

class GetCuisinesUseCase(
  private val repository: RestaurantRepository,
) : UseCase<GetCuisinesCommand, GetCuisinesResult> {

  override suspend operator fun invoke(command: GetCuisinesCommand): GetCuisinesResult =
    runCatching { RestaurantId.of(command.restaurantId) }.fold(
      onSuccess = { cuisinesOf(it) },
      onFailure = { GetCuisinesResult.InvalidRestaurant(it.message.orEmpty()) },
    )

  private suspend fun cuisinesOf(restaurantId: RestaurantId): GetCuisinesResult =
    repository.findById(restaurantId)
      ?.let { GetCuisinesResult.Success(it.cuisines) }
      ?: GetCuisinesResult.RestaurantNotFound
}

// --- Update Cuisines ---

/** Replaces every cuisine of the restaurant with [cuisines], names of [Cuisine] not checked yet. */
data class UpdateCuisinesCommand(
  val managerId: String,
  val restaurantId: String,
  val cuisines: List<String>,
)

sealed interface UpdateCuisinesResult {
  data class Success(val cuisines: List<Cuisine>) : UpdateCuisinesResult
  data class InvalidRestaurant(val error: String) : UpdateCuisinesResult
  data class InvalidCuisines(val error: String) : UpdateCuisinesResult
  data object NotFound : UpdateCuisinesResult
  data object Unauthorized : UpdateCuisinesResult
}

class UpdateCuisinesUseCase(
  private val repository: RestaurantRepository,
) : UseCase<UpdateCuisinesCommand, UpdateCuisinesResult> {

  // Inputs are validated in this order: restaurant id, caller, cuisines; the first invalid one
  // decides the result, before the repository is touched.
  override suspend operator fun invoke(command: UpdateCuisinesCommand): UpdateCuisinesResult {
    val restaurantId = runCatching { RestaurantId.of(command.restaurantId) }
    val managerId = runCatching { UserId.of(command.managerId) }.getOrNull()
    val cuisines = runCatching { command.cuisines.map { Cuisine.of(it) } }
    return when {
      restaurantId.isFailure ->
        UpdateCuisinesResult.InvalidRestaurant(restaurantId.exceptionOrNull()?.message.orEmpty())
      managerId == null -> UpdateCuisinesResult.Unauthorized
      cuisines.isFailure ->
        UpdateCuisinesResult.InvalidCuisines(cuisines.exceptionOrNull()?.message.orEmpty())
      else -> update(restaurantId.getOrThrow(), managerId, cuisines.getOrThrow())
    }
  }

  private suspend fun update(
    restaurantId: RestaurantId,
    managerId: UserId,
    cuisines: List<Cuisine>,
  ): UpdateCuisinesResult {
    val restaurant = repository.findById(restaurantId)
    return when {
      restaurant == null -> UpdateCuisinesResult.NotFound
      restaurant.managerId != managerId -> UpdateCuisinesResult.Unauthorized
      // The list as a whole is checked by the aggregate (no repetitions, how many).
      else -> runCatching { restaurant.updateCuisines(cuisines) }.fold(
        onSuccess = {
          repository.update(restaurant)
          UpdateCuisinesResult.Success(restaurant.cuisines)
        },
        onFailure = { UpdateCuisinesResult.InvalidCuisines(it.message.orEmpty()) },
      )
    }
  }
}
