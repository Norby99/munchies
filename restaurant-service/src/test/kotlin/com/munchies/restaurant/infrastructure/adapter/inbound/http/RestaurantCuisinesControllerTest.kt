package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.application.RestaurantCuisinesService
import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.GetCuisinesResult
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesCommand
import com.munchies.restaurant.application.usecase.restaurant.UpdateCuisinesResult
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.NotFoundException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.UnauthorizedException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ValidationException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesRequest
import io.micronaut.http.HttpStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RestaurantCuisinesControllerTest {

  private lateinit var cuisinesService: RestaurantCuisinesService
  private lateinit var controller: RestaurantCuisinesController

  @BeforeEach
  fun setUp() {
    cuisinesService = mockk()
    controller = RestaurantCuisinesController(cuisinesService)
  }

  private fun get() = runBlocking { controller.getCuisines("restaurant-1") }

  private fun put(vararg cuisines: String) = runBlocking {
    controller.updateCuisines(
      "restaurant-1",
      UpdateCuisinesRequest("manager-1", arrayOf(*cuisines)),
    )
  }

  @Test
  fun `get returns 200 with the names of the cuisines`() {
    coEvery { cuisinesService.getCuisines(GetCuisinesCommand("restaurant-1")) } returns
      GetCuisinesResult.Success(listOf(Cuisine.SUSHI, Cuisine.JAPANESE))

    val response = get()

    assertEquals(HttpStatus.OK, response.status)
    assertEquals(listOf("SUSHI", "JAPANESE"), response.body().result.toList())
  }

  @Test
  fun `get reports an unknown or invalid restaurant`() {
    coEvery { cuisinesService.getCuisines(any()) } returnsMany listOf(
      GetCuisinesResult.RestaurantNotFound,
      GetCuisinesResult.InvalidRestaurant("bad id"),
    )

    assertThrows<NotFoundException> { get() }
    assertEquals("bad id", assertThrows<ValidationException> { get() }.message)
  }

  @Test
  fun `put maps the request to a command and returns the saved cuisines`() {
    coEvery { cuisinesService.updateCuisines(any()) } returns
      UpdateCuisinesResult.Success(listOf(Cuisine.PIZZA))

    val response = put("PIZZA")

    assertEquals(HttpStatus.OK, response.status)
    assertEquals(listOf("PIZZA"), response.body().result.toList())
    coVerify {
      cuisinesService.updateCuisines(
        UpdateCuisinesCommand("manager-1", "restaurant-1", listOf("PIZZA")),
      )
    }
  }

  @Test
  fun `put reports why the cuisines were not saved`() {
    coEvery { cuisinesService.updateCuisines(any()) } returnsMany listOf(
      UpdateCuisinesResult.InvalidCuisines("unknown cuisine: KEBAB"),
      UpdateCuisinesResult.InvalidRestaurant("bad id"),
      UpdateCuisinesResult.NotFound,
      UpdateCuisinesResult.Unauthorized,
    )

    assertEquals(
      "unknown cuisine: KEBAB",
      assertThrows<ValidationException> { put("KEBAB") }.message,
    )
    assertEquals("bad id", assertThrows<ValidationException> { put() }.message)
    assertThrows<NotFoundException> { put() }
    assertThrows<UnauthorizedException> { put() }
  }
}
