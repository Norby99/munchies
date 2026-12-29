package com.munchies.restaurant.application.usecase.restaurant

import com.munchies.restaurant.application.UseCase
import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.aggregate.RestaurantDetails
import com.munchies.restaurant.domain.repository.RestaurantRepository
import com.munchies.restaurant.domain.valueobject.RestaurantId
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.GeoPoint
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import jakarta.inject.Singleton
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger(RestaurantUseCases::class.java)

@Singleton
data class RestaurantUseCases(val repository: RestaurantRepository) {
  val create = CreateRestaurantUseCase(repository)
  val update = UpdateRestaurantUseCase(repository)
  val delete = DeleteRestaurantUseCase(repository)
  val getDetails = GetRestaurantUseCase(repository)
  val getManagerRestaurants = GetManagerRestaurantsUseCase(repository)
  val search = SearchRestaurantsUseCase(repository)
  val getCapacityPolicy = GetCapacityPolicyUseCase(repository)
  val updateCapacityPolicy = UpdateCapacityPolicyUseCase(repository)
  val getRestaurantLocation = GetRestaurantLocationUseCase(repository)
  val updateRestaurantLocation = UpdateRestaurantLocationUseCase(repository)
  val getTables = GetTablesUseCase(repository)
  val updateTables = UpdateTablesUseCase(repository)
  val getDeliveryZones = GetDeliveryZonesUseCase(repository)
  val updateDeliveryZones = UpdateDeliveryZonesUseCase(repository)
  val getKitchenSetup = GetKitchenSetupUseCase(repository)
  val updateKitchenSetup = UpdateKitchenSetupUseCase(repository)
  val getCuisines = GetCuisinesUseCase(repository)
  val updateCuisines = UpdateCuisinesUseCase(repository)
}

// --- Get Restaurant ---

data class GetRestaurantCommand(
  val restaurantId: String,
)

sealed interface GetRestaurantResult {
  data class Success(val restaurant: Restaurant) : GetRestaurantResult
  data class InvalidRestaurant(val error: String) : GetRestaurantResult
  data object NotFound : GetRestaurantResult
}

class GetRestaurantUseCase(
  private val repository: RestaurantRepository,
) : UseCase<GetRestaurantCommand, GetRestaurantResult> {
  override suspend operator fun invoke(command: GetRestaurantCommand): GetRestaurantResult {
    return runCatching {
      repository.findById(RestaurantId.of(command.restaurantId))
        ?.let { GetRestaurantResult.Success(it) }
        ?: GetRestaurantResult.NotFound
    }.getOrElse { GetRestaurantResult.InvalidRestaurant(it.message.orEmpty()) }
  }
}

// --- Get Manager Restaurants ---

data class GetManagerRestaurantsCommand(
  val managerId: String,
)

sealed interface GetManagerRestaurantsResult {
  data class Success(val restaurants: List<Restaurant>) : GetManagerRestaurantsResult
  data class ValidationError(val error: String) : GetManagerRestaurantsResult
}

class GetManagerRestaurantsUseCase(
  private val repository: RestaurantRepository,
) : UseCase<GetManagerRestaurantsCommand, GetManagerRestaurantsResult> {
  override suspend operator fun invoke(
    command: GetManagerRestaurantsCommand,
  ): GetManagerRestaurantsResult {
    return runCatching {
      val managerId = UserId.of(command.managerId)
      val restaurants = repository.findAllByManagerId(managerId)
      GetManagerRestaurantsResult.Success(restaurants)
    }.getOrElse { GetManagerRestaurantsResult.ValidationError(it.message.orEmpty()) }
  }
}

// --- Search Restaurants ---

/**
 * Customer-facing search: [query] is matched, ignoring case, against the restaurant's name and
 * address; a blank query lists every restaurant.
 *
 * With a point ([lat] and [lng], always together), only the restaurants within [radiusKm] of it are
 * returned, nearest first. Restaurants whose location is not set are then left out. The distance is
 * a straight line: whether an address can be delivered to is scheduler-service's decision.
 *
 * With [cuisines], names not checked yet, only the restaurants with at least one of them are
 * returned; those whose manager has not chosen any are then left out.
 */
data class SearchRestaurantsCommand(
  val query: String,
  val lat: Double? = null,
  val lng: Double? = null,
  val radiusKm: Double? = null,
  val cuisines: List<String> = emptyList(),
)

sealed interface SearchRestaurantsResult {
  data class Success(val restaurants: List<Restaurant>) : SearchRestaurantsResult
  data class ValidationError(val error: String) : SearchRestaurantsResult
}

/**
 * The distance is computed here, on every restaurant matching the text, which are all loaded in
 * memory (as a blank search already does). If the data grows, the next step is to let MongoDB do it
 * with a `2dsphere` index.
 */
class SearchRestaurantsUseCase(
  private val repository: RestaurantRepository,
) : UseCase<SearchRestaurantsCommand, SearchRestaurantsResult> {

  private data class Area(val centre: GeoPoint, val radiusKm: Double)

  /** What to keep of the restaurants matching the text; null or empty means no filter. */
  private data class Filters(val area: Area?, val cuisines: Set<Cuisine>)

  override suspend operator fun invoke(command: SearchRestaurantsCommand): SearchRestaurantsResult {
    val query = command.query.trim()
    val filters = runCatching {
      require(query.length <= MAX_QUERY_LENGTH) {
        "The search text cannot exceed $MAX_QUERY_LENGTH characters"
      }
      Filters(areaOf(command), command.cuisines.map { Cuisine.of(it) }.toSet())
    }.getOrElse { return SearchRestaurantsResult.ValidationError(it.message.orEmpty()) }

    // Sorted by name for a stable, readable list, and capped so that a blank or very short
    // query cannot return the whole collection in one response. The cap comes last: applied
    // earlier, it could drop the nearest restaurants, or the only ones with the right cuisine.
    val byName = repository.search(query)
      .filter { filters.cuisines.isEmpty() || it.cuisines.any(filters.cuisines::contains) }
      .sortedBy { it.name.value.lowercase() }
    val restaurants = if (filters.area == null) byName else byName.nearestIn(filters.area)
    return SearchRestaurantsResult.Success(restaurants.take(MAX_RESULTS))
  }

  /** The area to search, or null when [command] has no point. Throws if it is not valid. */
  private fun areaOf(command: SearchRestaurantsCommand): Area? {
    val lat = command.lat
    val lng = command.lng
    if (lat == null || lng == null) {
      require(lat == null && lng == null) { "lat and lng must be given together" }
      require(command.radiusKm == null) { "radiusKm needs lat and lng" }
      return null
    }
    val radius = command.radiusKm ?: DEFAULT_RADIUS_KM
    require(radius > 0 && radius <= MAX_RADIUS_KM) {
      "radiusKm must be greater than 0 and at most $MAX_RADIUS_KM"
    }
    return Area(GeoPoint(lat, lng), radius)
  }

  /** The restaurants of this list located within [area], nearest first. */
  private fun List<Restaurant>.nearestIn(area: Area): List<Restaurant> = mapNotNull { restaurant ->
    restaurant.location?.let { restaurant to area.centre.distanceKmTo(it) }
  }
    .filter { (_, distanceKm) -> distanceKm <= area.radiusKm }
    .sortedBy { (_, distanceKm) -> distanceKm }
    .map { (restaurant, _) -> restaurant }

  companion object {
    /** Upper bound of the restaurants returned by one search. */
    const val MAX_RESULTS = 50

    /** Longest accepted search text, after trimming. */
    const val MAX_QUERY_LENGTH = 100

    /** Radius used when a point is given without one. */
    const val DEFAULT_RADIUS_KM = 1.0

    /** Largest accepted radius. */
    const val MAX_RADIUS_KM = 10.0
  }
}

// --- Create Restaurant ---

data class CreateRestaurantCommand(
  val managerId: String,
  val name: String,
  val address: String,
  val phone: String,
  val email: String,
)

sealed interface CreateRestaurantResult {
  data class Success(val restaurantId: String) : CreateRestaurantResult
  data class InvalidRestaurant(val error: String) : CreateRestaurantResult
  data object NameAlreadyExists : CreateRestaurantResult
}

class CreateRestaurantUseCase(
  private val repository: RestaurantRepository,
) : UseCase<CreateRestaurantCommand, CreateRestaurantResult> {

  override suspend operator fun invoke(command: CreateRestaurantCommand): CreateRestaurantResult {
    return runCatching {
      val managerId = UserId.of(command.managerId)
      val details = RestaurantDetails(
        name = RestaurantName.of(command.name),
        address = Address.of(command.address),
        phone = Phone.of(command.phone),
        email = Email.of(command.email),
      )

      if (repository.findAllByManagerId(managerId)
          .any { it.details.name == details.name }
      ) {
        return CreateRestaurantResult.NameAlreadyExists
      }

      val restaurant = Restaurant.create(
        managerId = managerId,
        details = details,
      )

      repository.save(restaurant)
      logger.info(
        "Restaurant {} created by manager {}",
        restaurant.id.value,
        managerId.value,
      )

      CreateRestaurantResult.Success(restaurantId = restaurant.id.value)
    }.getOrElse { CreateRestaurantResult.InvalidRestaurant(it.message.orEmpty()) }
  }
}

// --- Update Restaurant ---

data class UpdateRestaurantCommand(
  val managerId: String,
  val restaurantId: String,
  val name: String,
  val address: String,
  val phone: String,
  val email: String,
)

sealed interface UpdateRestaurantResult {
  data class Success(val restaurantId: String) : UpdateRestaurantResult
  data class InvalidRestaurant(val error: String) : UpdateRestaurantResult
  data object NotFound : UpdateRestaurantResult
  data object Unauthorized : UpdateRestaurantResult
  data object NameAlreadyExists : UpdateRestaurantResult
}

class UpdateRestaurantUseCase(
  private val repository: RestaurantRepository,
) : UseCase<UpdateRestaurantCommand, UpdateRestaurantResult> {

  override suspend operator fun invoke(command: UpdateRestaurantCommand): UpdateRestaurantResult {
    return runCatching {
      val restaurantId = RestaurantId.of(command.restaurantId)
      val managerId = UserId.of(command.managerId)
      val restaurant = repository.findById(restaurantId)
      when {
        restaurant == null -> UpdateRestaurantResult.NotFound
        restaurant.managerId != managerId -> UpdateRestaurantResult.Unauthorized
        repository.findAllByManagerId(managerId)
          .any { it.id != restaurant.id && it.details.name == RestaurantName.of(command.name) }
        -> UpdateRestaurantResult.NameAlreadyExists
        else -> {
          val newDetails = RestaurantDetails(
            name = RestaurantName.of(command.name),
            address = Address.of(command.address),
            phone = Phone.of(command.phone),
            email = Email.of(command.email),
          )
          restaurant.updateDetails(newDetails)
          repository.update(restaurant)
          logger.info("Restaurant {} details updated", restaurant.id.value)
          UpdateRestaurantResult.Success(restaurantId = restaurant.id.value)
        }
      }
    }.getOrElse { UpdateRestaurantResult.InvalidRestaurant(it.message.orEmpty()) }
  }
}

// --- Delete Restaurant ---

data class DeleteRestaurantCommand(
  val restaurantId: String,
  val managerId: String,
)

sealed interface DeleteRestaurantResult {
  data class Success(val restaurantId: String) : DeleteRestaurantResult
  data class InvalidRestaurant(val error: String) : DeleteRestaurantResult
  data object NotFound : DeleteRestaurantResult
  data object Unauthorized : DeleteRestaurantResult
}

class DeleteRestaurantUseCase(
  private val repository: RestaurantRepository,
) : UseCase<DeleteRestaurantCommand, DeleteRestaurantResult> {
  override suspend operator fun invoke(command: DeleteRestaurantCommand): DeleteRestaurantResult {
    return runCatching {
      val restaurant = repository.findById(RestaurantId.of(command.restaurantId))
      when {
        restaurant == null -> DeleteRestaurantResult.NotFound
        restaurant.managerId.value != command.managerId -> {
          logger.warn(
            "Refused to delete restaurant {}: requested by a user who is not its manager",
            restaurant.id.value,
          )
          DeleteRestaurantResult.Unauthorized
        }
        else -> {
          repository.delete(restaurant)
          logger.info("Restaurant {} deleted", restaurant.id.value)
          DeleteRestaurantResult.Success(restaurantId = restaurant.id.value)
        }
      }
    }.getOrElse { DeleteRestaurantResult.InvalidRestaurant(it.message.orEmpty()) }
  }
}
