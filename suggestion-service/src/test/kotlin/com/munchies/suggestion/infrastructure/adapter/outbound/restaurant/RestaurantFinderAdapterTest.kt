package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.restaurant.infrastructure.adapter.dto.RestaurantDto
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SearchArea
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Found
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.InvalidSearch
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult.Companion.Unavailable
import com.sun.net.httpserver.HttpServer
import io.kotest.matchers.shouldBe
import io.micronaut.context.ApplicationContext
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/**
 * Runs the real HTTP client against a small server: what matters here is what goes on the wire, and
 * that the answers can be read.
 */
class RestaurantFinderAdapterTest {
  private val requests = CopyOnWriteArrayList<String>()

  /** Status and body by path; any other path is a 404. */
  private val answers = mutableMapOf<String, Pair<Int, String>>()

  private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
    createContext("/") { exchange ->
      val uri = exchange.requestURI
      requests += uri.rawPath + uri.rawQuery?.let { "?" + URLDecoder.decode(it, "UTF-8") }.orEmpty()
      val (status, body) = answers[uri.path] ?: (404 to """{"result":"Not found","code":404}""")
      exchange.responseHeaders.add("Content-Type", "application/json")
      exchange.sendResponseHeaders(status, body.toByteArray().size.toLong())
      exchange.responseBody.use { it.write(body.toByteArray()) }
    }
    start()
  }
  private val context = ApplicationContext.run(
    mapOf(
      "micronaut.http.services.restaurant-service.url" to "http://127.0.0.1:${server.address.port}",
    ),
  )
  private val finder = context.getBean(RestaurantFinder::class.java)

  @AfterEach
  fun stop() {
    context.close()
    server.stop(0)
  }

  private fun dto(id: String, vararg cuisines: String) =
    RestaurantDto(id, "Name of $id", "Address", "Phone", "Email", arrayOf(*cuisines))

  private fun restaurant(id: String, vararg cuisines: String) =
    Restaurant(RestaurantId(id), "Name of $id", cuisines.toList())

  private fun searchAnswers(vararg restaurants: RestaurantDto) {
    answers["/restaurants/"] = 200 to SearchRestaurantsResponse(arrayOf(*restaurants)).toJson()
  }

  @Test
  fun `searches by cuisine and area, keeping the order of the answer`() {
    searchAnswers(dto("b", "PIZZA", "ITALIAN"), dto("a"))

    val result = finder.search(listOf("PIZZA", "SUSHI"), SearchArea(44.5, -11.25, 2.5))

    result shouldBe Found(listOf(restaurant("b", "PIZZA", "ITALIAN"), restaurant("a")))
    requests.single().substringBefore('?') shouldBe "/restaurants/"
    requests.single().substringAfter('?').split('&').toSet() shouldBe
      setOf("lat=44.5", "lng=-11.25", "radiusKm=2.5", "cuisine=PIZZA,SUSHI")
  }

  @Test
  fun `leaves out of the search what is not given`() {
    searchAnswers()

    finder.search(emptyList(), null) shouldBe Found(emptyList())
    finder.search(emptyList(), SearchArea(44.5, 11.25)) shouldBe Found(emptyList())

    requests shouldBe listOf("/restaurants/", "/restaurants/?lat=44.5&lng=11.25")
  }

  @Test
  fun `a search refused by restaurant-service is invalid`() {
    answers["/restaurants/"] = 422 to """{"result":"unknown cuisine: X","code":422}"""

    finder.search(listOf("X"), null) shouldBe InvalidSearch
  }

  @Test
  fun `a blank cuisine is invalid, as restaurant-service would search for any`() {
    finder.search(listOf(" "), null) shouldBe InvalidSearch

    requests shouldBe emptyList()
  }

  @Test
  fun `finds restaurants by id in the given order, skipping unknown ones`() {
    listOf(dto("a"), dto("b", "SUSHI")).forEach {
      answers["/restaurants/${it.id}/"] = 200 to GetRestaurantResponse(it).toJson()
    }

    val result = finder.find(listOf("b", "gone", "a", "b").map { RestaurantId(it) })

    result shouldBe Found(listOf(restaurant("b", "SUSHI"), restaurant("a")))
    requests shouldBe listOf("/restaurants/b/", "/restaurants/gone/", "/restaurants/a/")
  }

  @Test
  fun `an id refused by restaurant-service is skipped like an unknown one`() {
    answers["/restaurants/odd/"] = 422 to """{"result":"invalid id","code":422}"""

    finder.find(listOf(RestaurantId("odd"))) shouldBe Found(emptyList())
  }

  @Test
  fun `an id cannot reach another endpoint`() {
    finder.find(listOf(RestaurantId("manager/m1"))) shouldBe Found(emptyList())

    requests shouldBe listOf("/restaurants/manager%2Fm1/")
  }

  @Test
  fun `an error or no answer at all is unavailable`() {
    answers["/restaurants/"] = 500 to """{"result":"boom","code":500}"""
    answers["/restaurants/a/"] = 500 to """{"result":"boom","code":500}"""
    finder.search(emptyList(), null) shouldBe Unavailable
    finder.find(listOf(RestaurantId("a"))) shouldBe Unavailable

    server.stop(0)
    finder.search(emptyList(), null) shouldBe Unavailable
  }
}
