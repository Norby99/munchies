package com.munchies.suggestion.fixtures

import com.munchies.restaurant.infrastructure.adapter.dto.CategoryDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuItemDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuSummaryDto
import com.munchies.restaurant.infrastructure.adapter.dto.RestaurantDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityType
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

/**
 * Stand-in for restaurant-service in component tests: a tiny HTTP server answering the
 * endpoints suggestion-service reads, with the same JSON contracts (built from `restaurant-shared`).
 *
 * Component tests mock every other microservice and nothing else, so suggestion-service's real
 * client, parsing and menu cache run against it. Every restaurant serves one menu with
 * [MENU_ITEM_IDS], except [UNKNOWN_RESTAURANT], which has no menus: that is how the real service
 * answers for an unknown id. The menu of [CLOSED_RESTAURANT] is not valid any more.
 *
 * Any id is a restaurant, except [UNKNOWN_RESTAURANT]. A search for `PIZZA`, or for anything, finds
 * two of them; `MARTIAN` is not a cuisine, and there is none with the others. [failing] makes it answer `500` to every request.
 */
class FakeRestaurantService {
  private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

  @Volatile var failing = false

  val url: String get() = "http://127.0.0.1:${server.address.port}"

  init {
    server.createContext("/") { exchange ->
      val path = exchange.requestURI.path
      val (status, body) = when {
        failing -> 500 to """{"result":"boom","code":500}"""
        path.trimEnd('/') == "/restaurant/$UNKNOWN_RESTAURANT/menus" ->
          200 to GetRestaurantMenusResponse(emptyArray()).toJson()
        MENU.matches(path) -> 200 to menu(closed = CLOSED_RESTAURANT in path).toJson()
        MENUS.matches(path) -> 200 to GetRestaurantMenusResponse(
          arrayOf(MenuSummaryDto(MENU_ID, "Lunch")),
        ).toJson()
        path == "/restaurants/" -> search(exchange.requestURI.query.orEmpty())
        path == "/restaurants/$UNKNOWN_RESTAURANT/" -> NOT_FOUND
        RESTAURANT.matches(path) ->
          200 to
            GetRestaurantResponse(
              restaurant(path.removePrefix("/restaurants/").trimEnd('/')),
            ).toJson()
        else -> NOT_FOUND
      }
      val bytes = body.toByteArray()
      exchange.responseHeaders.add("Content-Type", "application/json")
      exchange.sendResponseHeaders(status, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.start()
  }

  private fun search(query: String): Pair<Int, String> = when {
    "MARTIAN" in query -> 422 to """{"result":"unknown cuisine: MARTIAN","code":422}"""
    "cuisine=" in query && "PIZZA" !in query -> 200 to SearchRestaurantsResponse().toJson()
    else -> 200 to SearchRestaurantsResponse(
      arrayOf(restaurant("pizzeria-1"), restaurant("pizzeria-2")),
    ).toJson()
  }

  private fun restaurant(id: String) =
    RestaurantDto(id, "Name of $id", "Address", "Phone", "Email", arrayOf("PIZZA"))

  private fun menu(closed: Boolean) = GetMenuResponse(
    MenuDto(
      MENU_ID,
      "Lunch",
      arrayOf(
        CategoryDto(
          "category-1",
          "Mains",
          MENU_ITEM_IDS.map { MenuItemDto(it, "Name of $it", "Description", "9.50") }
            .toTypedArray(),
        ),
      ),
      validity = if (closed) {
        arrayOf(ValidityDto(ValidityType.UNTIL, mapOf("end" to "2000-01-01")))
      } else {
        emptyArray()
      },
    ),
  )

  companion object {
    const val UNKNOWN_RESTAURANT = "unknown-restaurant"
    const val CLOSED_RESTAURANT = "closed-restaurant"
    val MENU_ITEM_IDS = listOf("item-1", "item-2", "item-3")

    private const val MENU_ID = "menu-1"
    private val NOT_FOUND = 404 to """{"result":"Not found","code":404}"""
    private val RESTAURANT = Regex("/restaurants/[^/]+/")
    private val MENUS = Regex("/restaurant/[^/]+/menus/?")
    private val MENU = Regex("/restaurant/[^/]+/menus/$MENU_ID/?")
  }
}
