package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client

import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.web.config.RestaurantServiceConfig
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.QueryValue
import io.micronaut.http.client.annotation.Client

/**
 * Declarative HTTP client for restaurant-service's restaurant endpoints. Null parameters are left
 * out of the query. As in [RestaurantMenuClient], a 404 is returned as null.
 */
@Client(id = RestaurantServiceConfig.SERVICE_NAME, path = RestaurantServiceConfig.SERVICE_PATH)
interface RestaurantClient {

  /**
   * [cuisines] are names separated by commas.
   *
   * The slash is needed because the path is empty, and Micronaut would then call one named after
   * this function.
   */
  @Get("/" + RestaurantServiceConfig.SEARCH_RESTAURANTS_PATH)
  fun searchRestaurants(
    @QueryValue(RestaurantServiceConfig.CUISINE_QUERY_PARAM) cuisines: String?,
    @QueryValue(RestaurantServiceConfig.LAT_QUERY_PARAM) lat: Double?,
    @QueryValue(RestaurantServiceConfig.LNG_QUERY_PARAM) lng: Double?,
    @QueryValue(RestaurantServiceConfig.RADIUS_KM_QUERY_PARAM) radiusKm: Double?,
  ): SearchRestaurantsResponse?

  @Get(RestaurantServiceConfig.GET_RESTAURANT_PATH)
  fun getRestaurant(@PathVariable restaurantId: String): GetRestaurantResponse?
}
