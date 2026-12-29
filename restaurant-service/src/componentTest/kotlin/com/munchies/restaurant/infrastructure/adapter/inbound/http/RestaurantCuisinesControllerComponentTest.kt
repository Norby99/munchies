package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.getCuisinesResponseFromJson
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.searchRestaurantsResponseFromJson
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.updateCuisinesResponseFromJson
import com.munchies.restaurant.infrastructure.adapter.outbound.mongo.repository.MongoCrudRestaurantRepository
import com.munchies.restaurant.infrastructure.adapter.outbound.mongo.repository.MongoRestaurantRepository
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * Component test of `GET`/`PUT /restaurants/{id}/cuisines`, over HTTP and against a real MongoDB.
 * The answers are read with the parsers of `restaurant-shared`, as the gateway does: they refuse
 * any field they do not know.
 */
@MicronautTest(environments = ["prod"], transactional = false)
class RestaurantCuisinesControllerComponentTest : BaseMenuController() {

  @Inject
  lateinit var restaurantRepository: MongoRestaurantRepository

  @Inject
  lateinit var mongoCrudRestaurantRepository: MongoCrudRestaurantRepository

  private val managerId = UserId()
  private lateinit var restaurantId: String

  @BeforeEach
  fun seedRestaurant() {
    val restaurant = Restaurant.create(
      managerId = managerId,
      name = RestaurantName.of("Trattoria da Piero"),
      address = Address.of("Via Emilia 10, Forli"),
      phone = Phone.of("+39 333 1234567"),
      email = Email.of("info@example.com"),
    )
    restaurantRepository.save(restaurant)
    restaurantId = restaurant.id.value
  }

  @AfterEach
  fun cleanupMongo() {
    mongoCrudRestaurantRepository.deleteAll()
  }

  private fun cuisines(): List<String> {
    val json = httpGet<String>("/restaurants/$restaurantId/cuisines").body()!!
    return getCuisinesResponseFromJson(json).result.toList()
  }

  private fun save(vararg cuisines: String): List<String> {
    val request = UpdateCuisinesRequest(managerId.value, arrayOf(*cuisines))
    val json = httpPut<String>("/restaurants/$restaurantId/cuisines", request).body()!!
    return updateCuisinesResponseFromJson(json).result.toList()
  }

  @Test
  fun `the manager's cuisines are saved, replaced and removed`() {
    cuisines() shouldBe emptyList()

    save("PIZZA", "ITALIAN") shouldBe listOf("PIZZA", "ITALIAN")
    cuisines() shouldBe listOf("PIZZA", "ITALIAN")

    save("VEGAN") shouldBe listOf("VEGAN")
    save() shouldBe emptyList()
    cuisines() shouldBe emptyList()
  }

  @Test
  fun `search results carry the cuisines, which survive an update of the details`() {
    save("SUSHI")
    val details = UpdateRestaurantRequest(
      managerId = managerId.value,
      name = "Sushi da Piero",
      address = "Via Emilia 10, Forli",
      phone = "+39 333 1234567",
      email = "info@example.com",
    )
    httpPut<String>("/restaurants/$restaurantId", details).status shouldBe HttpStatus.OK

    val json = httpGet<String>("/restaurants/?q=sushi").body()!!
    val found = searchRestaurantsResponseFromJson(json).result.single()
    found.name shouldBe "Sushi da Piero"
    found.cuisines.toList() shouldBe listOf("SUSHI")
  }

  @Test
  fun `a cuisine outside the list is a validation error and changes nothing`() {
    save("GREEK")

    val error = assertThrows<HttpClientResponseException> { save("PIZZA", "KEBAB") }

    error.status shouldBe HttpStatus.UNPROCESSABLE_ENTITY
    cuisines() shouldBe listOf("GREEK")
  }
}
