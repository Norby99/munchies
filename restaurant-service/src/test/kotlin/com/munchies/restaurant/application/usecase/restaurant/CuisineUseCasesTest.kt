package com.munchies.restaurant.application.usecase.restaurant

import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.repository.RestaurantRepository
import com.munchies.restaurant.domain.valueobject.RestaurantId
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CuisineUseCasesTest {

  private lateinit var repository: RestaurantRepository
  private lateinit var getUseCase: GetCuisinesUseCase
  private lateinit var updateUseCase: UpdateCuisinesUseCase
  private lateinit var manager: UserId
  private lateinit var restaurant: Restaurant

  @BeforeEach
  fun setUp() {
    repository = mockk(relaxed = true)
    getUseCase = GetCuisinesUseCase(repository)
    updateUseCase = UpdateCuisinesUseCase(repository)
    manager = UserId.of("manager-1")
    restaurant = Restaurant.create(
      managerId = manager,
      name = RestaurantName.of("Trattoria"),
      address = Address.of("Via Roma 1"),
      phone = Phone.of("+39 0541 000000"),
      email = Email.of("info@trattoria.com"),
    )
    every { repository.findById(restaurant.id) } returns restaurant
  }

  private fun get(restaurantId: String): GetCuisinesResult = runBlocking {
    getUseCase(GetCuisinesCommand(restaurantId))
  }

  private fun update(
    managerId: String,
    vararg cuisines: String,
    restaurantId: String = restaurant.id.value,
  ): UpdateCuisinesResult = runBlocking {
    updateUseCase(UpdateCuisinesCommand(managerId, restaurantId, cuisines.toList()))
  }

  private fun assertRejected(result: UpdateCuisinesResult) {
    assertTrue(result is UpdateCuisinesResult.InvalidCuisines, "was $result")
    assertTrue(restaurant.cuisines.isEmpty())
    verify(exactly = 0) { repository.update(any()) }
  }

  @Test
  fun `a restaurant has no cuisines until the manager chooses them`() {
    assertEquals(GetCuisinesResult.Success(emptyList()), get(restaurant.id.value))
  }

  @Test
  fun `get returns the cuisines in the manager's order`() {
    restaurant.updateCuisines(listOf(Cuisine.SUSHI, Cuisine.JAPANESE))
    assertEquals(
      GetCuisinesResult.Success(listOf(Cuisine.SUSHI, Cuisine.JAPANESE)),
      get(restaurant.id.value),
    )
  }

  @Test
  fun `an unknown or invalid restaurant is reported`() {
    val unknown = RestaurantId()
    every { repository.findById(unknown) } returns null

    assertEquals(GetCuisinesResult.RestaurantNotFound, get(unknown.value))
    assertTrue(get(" ") is GetCuisinesResult.InvalidRestaurant)
    assertEquals(
      UpdateCuisinesResult.NotFound,
      update(manager.value, "PIZZA", restaurantId = unknown.value),
    )
    assertTrue(
      update(manager.value, "PIZZA", restaurantId = " ") is UpdateCuisinesResult.InvalidRestaurant,
    )
  }

  @Test
  fun `the owner replaces every cuisine`() {
    update(manager.value, "GREEK")
    val result = update(manager.value, "PIZZA", "MIDDLE_EASTERN")

    val expected = listOf(Cuisine.PIZZA, Cuisine.MIDDLE_EASTERN)
    assertEquals(UpdateCuisinesResult.Success(expected), result)
    assertEquals(expected, restaurant.cuisines)
    verify(exactly = 2) { repository.update(restaurant) }
  }

  @Test
  fun `the owner can remove every cuisine`() {
    update(manager.value, "PIZZA")
    assertEquals(UpdateCuisinesResult.Success(emptyList()), update(manager.value))
    assertTrue(restaurant.cuisines.isEmpty())
  }

  @Test
  fun `nobody else can change the cuisines`() {
    listOf("someone-else", " ").forEach {
      assertEquals(UpdateCuisinesResult.Unauthorized, update(it, "PIZZA"))
    }
    assertTrue(restaurant.cuisines.isEmpty())
    verify(exactly = 0) { repository.update(any()) }
  }

  @Test
  fun `a name that is not in the list is rejected, and named in the error`() {
    val result = update(manager.value, "PIZZA", "KEBAB")
    assertRejected(result)
    assertEquals(
      "unknown cuisine: KEBAB",
      (result as UpdateCuisinesResult.InvalidCuisines).error,
    )
  }

  @Test
  fun `repeated cuisines are rejected`() {
    assertRejected(update(manager.value, "PIZZA", "PIZZA"))
  }

  @Test
  fun `more cuisines than the limit are rejected`() {
    val tooMany = Cuisine.entries.take(Restaurant.MAX_CUISINES + 1).map { it.name }
    assertRejected(update(manager.value, *tooMany.toTypedArray()))
  }
}
