package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.GeoPoint
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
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

/** Component test of `GET /restaurants/`, the customer search, against a real MongoDB. */
@MicronautTest(environments = ["prod"], transactional = false)
class SearchRestaurantsControllerComponentTest : BaseMenuController() {

  @Inject
  lateinit var restaurantRepository: MongoRestaurantRepository

  @Inject
  lateinit var mongoCrudRestaurantRepository: MongoCrudRestaurantRepository

  private fun restaurant(name: String, address: String): Restaurant = Restaurant.create(
    managerId = UserId(),
    name = RestaurantName.of(name),
    address = Address.of(address),
    phone = Phone.of("+39 333 1234567"),
    email = Email.of("info@example.com"),
  )

  @BeforeEach
  fun seed() {
    restaurantRepository.save(restaurant("Trattoria da Piero", "Via Emilia 10, Forli"))
    restaurantRepository.save(restaurant("Pizzeria Bella Napoli", "Via Roma 1, Cesena"))
  }

  @AfterEach
  fun cleanupMongo() {
    mongoCrudRestaurantRepository.deleteAll()
  }

  private fun search(path: String): List<String> {
    val response = httpGet<SearchRestaurantsResponse>(path)
    response.status shouldBe HttpStatus.OK
    return response.body()!!.result.map { it.name }
  }

  @Test
  fun `without q it lists every restaurant sorted by name`() {
    search("/restaurants/") shouldBe listOf("Pizzeria Bella Napoli", "Trattoria da Piero")
  }

  @Test
  fun `q filters by name or address ignoring case`() {
    search("/restaurants/?q=pizz") shouldBe listOf("Pizzeria Bella Napoli")
    search("/restaurants/?q=FORLI") shouldBe listOf("Trattoria da Piero")
    search("/restaurants/?q=kebab") shouldBe emptyList()
  }

  /**
   * Two restaurants 3.4 km and 100 m from Cesena's centre, besides those of [seed], which have no
   * location.
   */
  private fun seedLocated() {
    restaurantRepository.save(
      restaurant("Bar Lontano", "Via Mare 1, Cesena")
        .apply { updateLocation(GeoPoint(44.1700, 12.2431)) },
    )
    restaurantRepository.save(
      restaurant("Osteria Vicina", "Via Colle 2, Cesena")
        .apply { updateLocation(GeoPoint(44.1400, 12.2431)) },
    )
  }

  @Test
  fun `near a point it lists the restaurants in range, nearest first`() {
    seedLocated()

    search("/restaurants/?lat=44.1391&lng=12.2431") shouldBe listOf("Osteria Vicina")
    search("/restaurants/?lat=44.1391&lng=12.2431&radiusKm=5") shouldBe
      listOf("Osteria Vicina", "Bar Lontano")
    search("/restaurants/?q=bar&lat=44.1391&lng=12.2431&radiusKm=5") shouldBe listOf("Bar Lontano")
  }

  @Test
  fun `cuisine keeps the restaurants with any of the given ones`() {
    listOf("Zio Pino" to Cuisine.PIZZA, "Kyoto" to Cuisine.SUSHI, "El Paso" to Cuisine.MEXICAN)
      .forEach { (name, cuisine) ->
        val cooking = restaurant(name, "Via Colle 2, Cesena")
        cooking.updateCuisines(listOf(cuisine))
        restaurantRepository.save(cooking)
      }

    search("/restaurants/?cuisine=PIZZA") shouldBe listOf("Zio Pino")
    search("/restaurants/?cuisine=PIZZA,SUSHI") shouldBe listOf("Kyoto", "Zio Pino")
    search("/restaurants/?q=kyo&cuisine=PIZZA%2CSUSHI") shouldBe listOf("Kyoto")
    search("/restaurants/?q=pizz&cuisine=") shouldBe listOf("Pizzeria Bella Napoli")
    failureOf("cuisine=PIZZA,KEBAB").status shouldBe HttpStatus.UNPROCESSABLE_ENTITY
  }

  private fun failureOf(query: String): HttpClientResponseException =
    assertThrows<HttpClientResponseException>(query) { search("/restaurants/?$query") }

  @Test
  fun `an incomplete or out of range area is a validation error`() {
    listOf(
      "lat=44.1391",
      "radiusKm=5",
      "lat=91&lng=12.2431",
      "lat=44.1391&lng=12.2431&radiusKm=11",
    ).forEach { failureOf(it).status shouldBe HttpStatus.UNPROCESSABLE_ENTITY }
  }

  @Test
  fun `coordinates that are not numbers are refused, not ignored`() {
    listOf("lat=here&lng=there", "lat=44.1391&lng=12.2431&radiusKm=near").forEach {
      failureOf(it).status shouldBe HttpStatus.UNPROCESSABLE_ENTITY
    }
  }
}
