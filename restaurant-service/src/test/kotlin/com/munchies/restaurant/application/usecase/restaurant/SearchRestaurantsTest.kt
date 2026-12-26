package com.munchies.restaurant.application.usecase.restaurant

import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.GeoPoint
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import com.munchies.restaurant.infrastructure.persistence.InMemoryRestaurantRepository
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SearchRestaurantsTest {

  private lateinit var repository: InMemoryRestaurantRepository
  private lateinit var search: SearchRestaurantsUseCase

  private fun restaurant(name: String, address: String = "Via Roma 1, Cesena"): Restaurant =
    Restaurant.create(
      managerId = UserId(),
      name = RestaurantName.of(name),
      address = Address.of(address),
      phone = Phone.of("+39 333 1234567"),
      email = Email.of("info@example.com"),
    )

  private suspend fun names(query: String): List<String> {
    val result = search(SearchRestaurantsCommand(query))
    assertTrue(result is SearchRestaurantsResult.Success, "expected Success, got $result")
    return (result as SearchRestaurantsResult.Success).restaurants.map { it.name.value }
  }

  @BeforeEach
  fun setUp() {
    repository = InMemoryRestaurantRepository()
    search = SearchRestaurantsUseCase(repository)
    repository.save(restaurant("Trattoria da Piero", "Via Emilia 10, Forli"))
    repository.save(restaurant("pizzeria Bella Napoli"))
    repository.save(restaurant("Sushi Zen", "Corso Garibaldi 3, Forli"))
  }

  @Test
  fun `a blank query lists every restaurant sorted by name, ignoring case`() = runBlocking {
    assertEquals(listOf("pizzeria Bella Napoli", "Sushi Zen", "Trattoria da Piero"), names("  "))
  }

  @Test
  fun `matches the name ignoring case`() = runBlocking {
    assertEquals(listOf("pizzeria Bella Napoli"), names("PIZZ"))
  }

  @Test
  fun `matches the address too`() = runBlocking {
    assertEquals(listOf("Sushi Zen", "Trattoria da Piero"), names("forli"))
  }

  @Test
  fun `surrounding spaces are ignored`() = runBlocking {
    assertEquals(listOf("Sushi Zen"), names("  sushi "))
  }

  @Test
  fun `no match gives an empty list`() = runBlocking {
    assertEquals(emptyList<String>(), names("kebab"))
  }

  @Test
  fun `the result is capped at MAX_RESULTS`() = runBlocking {
    repeat(SearchRestaurantsUseCase.MAX_RESULTS + 5) { repository.save(restaurant("Bar $it")) }
    assertEquals(SearchRestaurantsUseCase.MAX_RESULTS, names("bar").size)
  }

  @Test
  fun `a query that is too long is a validation error`() = runBlocking {
    val result =
      search(SearchRestaurantsCommand("x".repeat(SearchRestaurantsUseCase.MAX_QUERY_LENGTH + 1)))
    assertTrue(result is SearchRestaurantsResult.ValidationError)
  }

  // --- Near a point. One hundredth of a degree of latitude is about 1.1 km. ---

  private val centre = GeoPoint(lat = 44.14, lng = 12.24)

  /** Saves a restaurant [km] kilometres north of [centre]. */
  private fun saveAt(km: Double, name: String) {
    val north = GeoPoint(centre.lat + km / KM_PER_DEGREE, centre.lng)
    repository.save(restaurant(name).apply { updateLocation(north) })
  }

  private fun near(query: String = "", radiusKm: Double? = null) =
    SearchRestaurantsCommand(query, centre.lat, centre.lng, radiusKm)

  private suspend fun names(command: SearchRestaurantsCommand): List<String> {
    val result = search(command)
    assertTrue(result is SearchRestaurantsResult.Success, "expected Success, got $result")
    return (result as SearchRestaurantsResult.Success).restaurants.map { it.name.value }
  }

  private suspend fun assertInvalid(command: SearchRestaurantsCommand) {
    val result = search(command)
    assertTrue(result is SearchRestaurantsResult.ValidationError, "expected an error, got $result")
  }

  @Test
  fun `near a point, keeps what is in range, nearest first, and drops the rest`() = runBlocking {
    saveAt(3.0, "A bit far")
    saveAt(1.0, "Next door")
    saveAt(6.0, "Too far")

    // The restaurants of setUp have no location: they are left out.
    assertEquals(listOf("Next door", "A bit far"), names(near(radiusKm = 5.0)))
  }

  @Test
  fun `near a point, the radius is 1 km unless given`() = runBlocking {
    saveAt(0.9, "Inside")
    saveAt(1.1, "Outside")

    assertEquals(listOf("Inside"), names(near()))
  }

  @Test
  fun `near a point, the text still filters`() = runBlocking {
    saveAt(0.2, "Bar Sport")
    saveAt(0.5, "Pizza Express")

    assertEquals(listOf("Pizza Express"), names(near(query = "pizza")))
  }

  @Test
  fun `near a point, a close restaurant is found however many others match`() = runBlocking {
    repeat(SearchRestaurantsUseCase.MAX_RESULTS + 5) { saveAt(8.0, "Bar $it") }
    saveAt(0.5, "Zeta")

    val found = names(near(radiusKm = 10.0))

    assertEquals("Zeta", found.first())
    assertEquals(SearchRestaurantsUseCase.MAX_RESULTS, found.size)
  }

  @Test
  fun `half a point is a validation error`() = runBlocking {
    assertInvalid(SearchRestaurantsCommand("", lat = 44.14))
    assertInvalid(SearchRestaurantsCommand("", lng = 12.24))
  }

  @Test
  fun `a radius without a point is a validation error`() = runBlocking {
    assertInvalid(SearchRestaurantsCommand("", radiusKm = 5.0))
  }

  @Test
  fun `coordinates off the map are a validation error`() = runBlocking {
    assertInvalid(SearchRestaurantsCommand("", lat = 91.0, lng = 12.24))
  }

  @Test
  fun `the radius must be above 0 and at most 10 km`() = runBlocking {
    saveAt(0.0, "Here")

    listOf(0.0, -1.0, 10.1, Double.NaN).forEach { assertInvalid(near(radiusKm = it)) }
    assertEquals(listOf("Here"), names(near(radiusKm = 10.0)))
  }

  // --- By cuisine ---

  private fun saveCooking(name: String, vararg cuisines: Cuisine) {
    repository.save(restaurant(name).apply { updateCuisines(cuisines.toList()) })
  }

  private fun cooking(vararg cuisines: String, query: String = "") =
    SearchRestaurantsCommand(query, cuisines = cuisines.toList())

  @Test
  fun `by cuisine, keeps the restaurants with any of them, sorted by name`() = runBlocking {
    saveCooking("Zio Pino", Cuisine.ITALIAN, Cuisine.PIZZA)
    saveCooking("Kyoto", Cuisine.JAPANESE, Cuisine.SUSHI)
    saveCooking("El Paso", Cuisine.MEXICAN)

    // The restaurants of setUp have no cuisines: they are left out, whatever their name says.
    assertEquals(listOf("Zio Pino"), names(cooking("PIZZA")))
    assertEquals(listOf("Kyoto", "Zio Pino"), names(cooking("PIZZA", "SUSHI", "JAPANESE")))
    assertEquals(emptyList<String>(), names(cooking("VEGAN")))
  }

  @Test
  fun `by cuisine, the text and the area still filter`() = runBlocking {
    saveAt(0.5, "Pizza Near")
    saveAt(5.0, "Pizza Far")
    saveAt(0.2, "Sushi Near")
    repository.search("").filter { it.location != null }.forEach {
      it.updateCuisines(listOf(if ("Pizza" in it.name.value) Cuisine.PIZZA else Cuisine.SUSHI))
      repository.update(it)
    }

    assertEquals(listOf("Pizza Near"), names(near().copy(cuisines = listOf("PIZZA"))))
    assertEquals(
      listOf("Sushi Near", "Pizza Near"),
      names(near().copy(cuisines = listOf("PIZZA", "SUSHI"))),
    )
    assertEquals(listOf("Pizza Far"), names(cooking("PIZZA", query = "far")))
  }

  @Test
  fun `by cuisine, a match is found however many other restaurants there are`() = runBlocking {
    repeat(SearchRestaurantsUseCase.MAX_RESULTS + 5) { saveCooking("Bar $it", Cuisine.BURGER) }
    saveCooking("Zeta", Cuisine.THAI)

    assertEquals(listOf("Zeta"), names(cooking("THAI")))
  }

  @Test
  fun `a cuisine outside the list is a validation error`() = runBlocking {
    assertInvalid(cooking("PIZZA", "KEBAB"))
    assertInvalid(cooking("pizza"))
    assertInvalid(cooking(""))
  }

  private companion object {
    const val KM_PER_DEGREE = 111.19
  }
}
