package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.suggestion.domain.model.Availability
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantMenuClient
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.exceptions.HttpClientResponseException
import org.slf4j.LoggerFactory

/**
 * Resolves a restaurant's whole menu from restaurant-service: lists the restaurant's menus, fetches
 * each one, and flattens every category's items into a single list.
 *
 * restaurant-service answers the menu listing with an empty list (not a 404) for an unknown
 * restaurant, so "no menus" is reported as [RestaurantNotFound], as is a 404 on any call.
 * Any other failure, including an unparseable price, is reported as [Unavailable].
 *
 * Items of menus that are closed now are included: each item carries the rules of its menu, so that
 * they can be checked at the time of use, however long the menu has been cached.
 */
class RestaurantMenuProviderAdapter(
  private val client: RestaurantMenuClient,
) : RestaurantMenuProvider {

  override fun getMenu(restaurantId: RestaurantId): MenuResult = try {
    val summaries = client.getRestaurantMenus(restaurantId.value)?.result.orEmpty()
    if (summaries.isEmpty()) {
      RestaurantNotFound
    } else {
      val menus = summaries.map { client.getMenu(restaurantId.value, it.id)?.result }
      if (menus.any { it == null }) {
        RestaurantNotFound
      } else {
        Success(menus.filterNotNull().flatMap { it.toMenuItems() })
      }
    }
  } catch (e: HttpClientResponseException) {
    if (e.status == HttpStatus.NOT_FOUND) {
      RestaurantNotFound
    } else {
      logger.warn("restaurant-service answered {} for restaurant {}", e.status, restaurantId.value)
      Unavailable
    }
  } catch (
    @Suppress("TooGenericExceptionCaught") e: Exception,
  ) {
    logger.warn("Could not fetch the menu of restaurant {}", restaurantId.value, e)
    Unavailable
  }

  private fun MenuDto.toMenuItems(): List<MenuItem> {
    val availability = availability()
    return categories.flatMap { category ->
      category.items.map { item ->
        MenuItem(
          id = MenuItemId(item.id),
          name = item.name,
          description = item.description,
          price = item.price.toDouble(),
          availability = availability,
        )
      }
    }
  }

  private fun MenuDto.availability(): List<Availability> = validity.mapNotNull { rule ->
    runCatching { rule.toAvailability() }.getOrElse {
      logger.warn(
        "Menu {} has a {} rule that cannot be read: its items are unavailable",
        id,
        rule.type,
      )
      Availability.Never
    }
  }

  private companion object {
    private val logger = LoggerFactory.getLogger(RestaurantMenuProviderAdapter::class.java)
  }
}
