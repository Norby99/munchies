package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.restaurant.infrastructure.adapter.dto.RestaurantDto
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SearchArea
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Found
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.InvalidSearch
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Unavailable
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantClient
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.exceptions.HttpClientResponseException
import org.slf4j.LoggerFactory

/** Finds restaurants through restaurant-service, which also checks cuisines and coordinates. */
class RestaurantFinderAdapter(
  private val client: RestaurantClient,
) : RestaurantFinder {

  override fun search(cuisines: List<String>, area: SearchArea?): FinderResult {
    // restaurant-service reads a blank list of cuisines as no filter at all.
    if (cuisines.any { it.isBlank() }) return InvalidSearch
    return resultOf(SEARCH) {
      val names = cuisines.joinToString(",").ifEmpty { null }
      client.searchRestaurants(names, area?.lat, area?.lng, area?.radiusKm)
        ?.let { response -> Found(response.result.map { it.toDomain() }) }
        // A search has no "not found": a 404 means that the endpoint itself was not reached.
        ?: unavailable(SEARCH, HttpStatus.NOT_FOUND)
    }
  }

  override fun find(ids: List<RestaurantId>): FinderResult = resultOf("get restaurants by id") {
    Found(ids.distinct().mapNotNull { restaurantOrNull(it) })
  }

  /** Null if there is no such restaurant, or if this could not be the id of one. */
  private fun restaurantOrNull(id: RestaurantId): Restaurant? = try {
    client.getRestaurant(id.value)?.result?.toDomain()
  } catch (e: HttpClientResponseException) {
    if (e.isInvalidRequest()) null else throw e
  }

  // Status or type only: a message can quote the URL, which holds the customer's position.
  private fun resultOf(action: String, call: () -> FinderResult): FinderResult = try {
    call()
  } catch (e: HttpClientResponseException) {
    if (e.isInvalidRequest()) InvalidSearch else unavailable(action, e.status)
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    unavailable(action, e.javaClass.simpleName)
  }

  private fun unavailable(action: String, cause: Any): FinderResult {
    logger.warn("Could not {}: {}", action, cause)
    return Unavailable
  }

  private fun HttpClientResponseException.isInvalidRequest() =
    status == HttpStatus.UNPROCESSABLE_ENTITY || status == HttpStatus.BAD_REQUEST

  private fun RestaurantDto.toDomain() = Restaurant(RestaurantId(id), name, cuisines.toList())

  private companion object {
    private const val SEARCH = "search restaurants"
    private val logger = LoggerFactory.getLogger(RestaurantFinderAdapter::class.java)
  }
}
