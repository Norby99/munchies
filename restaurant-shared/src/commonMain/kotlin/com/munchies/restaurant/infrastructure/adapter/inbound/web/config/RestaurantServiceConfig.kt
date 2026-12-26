package com.munchies.restaurant.infrastructure.adapter.inbound.web.config

import kotlin.js.JsExport

@JsExport
object RestaurantServiceConfig {
  const val SERVICE_NAME = "restaurant-service"
  const val SERVICE_PATH = "/restaurants/"
  const val CREATE_RESTAURANT_PATH = ""

  /** Customer search: `GET /restaurants/?q=<text>` (same path as creation, different method). */
  const val SEARCH_RESTAURANTS_PATH = ""
  const val SEARCH_QUERY_PARAM = "q"

  /**
   * Search near a point: latitude and longitude, always together, and an optional radius. Only
   * restaurants with a location within the radius are returned, nearest first.
   */
  const val LAT_QUERY_PARAM = "lat"
  const val LNG_QUERY_PARAM = "lng"
  const val RADIUS_KM_QUERY_PARAM = "radiusKm"

  /**
   * Search by cuisine: names from the fixed list `Cuisine` in restaurant-service, separated by
   * commas. Restaurants with at least one of them are returned.
   */
  const val CUISINE_QUERY_PARAM = "cuisine"
  const val GET_RESTAURANT_PATH = "{restaurantId}/"
  const val MANAGER_RESTAURANTS_PREFIX = "manager/"
  const val GET_MANAGER_RESTAURANTS_PATH = MANAGER_RESTAURANTS_PREFIX + "{managerId}/"
  const val UPDATE_RESTAURANT_PATH = "{restaurantId}/"
  const val DELETE_RESTAURANT_PATH = "{restaurantId}/"
  const val CAPACITY_POLICY_PATH = "{restaurantId}/capacity-policy/"
  const val RESTAURANT_LOCATION_PATH = "{restaurantId}/location/"
  const val TABLES_PATH = "{restaurantId}/tables/"
  const val DELIVERY_ZONES_PATH = "{restaurantId}/delivery-zones/"
  const val KITCHEN_SETUP_PATH = "{restaurantId}/kitchen-setup/"
  const val CUISINES_PATH = "{restaurantId}/cuisines/"

  const val SERVICE_PORT = 8080
}
