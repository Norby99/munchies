package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.restaurant.infrastructure.adapter.dto.CategoryDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuItemDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuSummaryDto
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.infrastructure.adapter.outbound.restaurant.client.RestaurantMenuClient
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.exceptions.HttpClientResponseException
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock

class RestaurantMenuProviderAdapterTest {

  private val restaurantId = RestaurantId("restaurant-1")

  private fun item(id: String, price: String) =
    MenuItemDto(id = id, name = "name-$id", description = "desc-$id", price = price)

  private fun menu(id: String, vararg categories: CategoryDto) =
    GetMenuResponse(MenuDto(id = id, name = "menu-$id", categories = arrayOf(*categories)))

  private fun summaries(vararg ids: String) = GetRestaurantMenusResponse(
    ids.map { MenuSummaryDto(id = it, name = "menu-$it") }.toTypedArray(),
  )

  @Test
  fun `flattens every item of every category of every menu`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doReturn summaries("lunch", "dinner")
      on { getMenu("restaurant-1", "lunch") } doReturn menu(
        "lunch",
        CategoryDto("c1", "Starters", arrayOf(item("1", "4.50"))),
        CategoryDto("c2", "Mains", arrayOf(item("2", "12"), item("3", "9.99"))),
      )
      on { getMenu("restaurant-1", "dinner") } doReturn menu(
        "dinner",
        CategoryDto("c3", "Desserts", arrayOf(item("4", "6.00"))),
      )
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe Success(
      listOf(
        MenuItem(MenuItemId("1"), "name-1", "desc-1", 4.5),
        MenuItem(MenuItemId("2"), "name-2", "desc-2", 12.0),
        MenuItem(MenuItemId("3"), "name-3", "desc-3", 9.99),
        MenuItem(MenuItemId("4"), "name-4", "desc-4", 6.0),
      ),
    )
  }

  @Test
  fun `returns restaurant not found when the restaurant has no menus`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doReturn summaries()
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe RestaurantNotFound
  }

  @Test
  fun `returns restaurant not found when the client answers 404 as null`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doReturn summaries("lunch")
      on { getMenu("restaurant-1", "lunch") } doReturn null
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe RestaurantNotFound
  }

  @Test
  fun `returns restaurant not found on a 404 response exception`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doThrow
        HttpClientResponseException("not found", HttpResponse.notFound<Any>())
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe RestaurantNotFound
  }

  @Test
  fun `returns unavailable on an error status`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doThrow
        HttpClientResponseException(
          "boom",
          HttpResponse.status<Any>(HttpStatus.SERVICE_UNAVAILABLE),
        )
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe Unavailable
  }

  @Test
  fun `returns unavailable when restaurant-service cannot be reached`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doThrow RuntimeException("connection refused")
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe Unavailable
  }

  @Test
  fun `returns unavailable when a price cannot be parsed`() {
    val client: RestaurantMenuClient = mock {
      on { getRestaurantMenus("restaurant-1") } doReturn summaries("lunch")
      on { getMenu("restaurant-1", "lunch") } doReturn menu(
        "lunch",
        CategoryDto("c1", "Starters", arrayOf(item("1", "not-a-price"))),
      )
    }

    RestaurantMenuProviderAdapter(client).getMenu(restaurantId) shouldBe Unavailable
  }
}
