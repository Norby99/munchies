package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.domain.port.SuggestionRepository
import com.munchies.suggestion.fixtures.FakeRestaurantService
import com.munchies.suggestion.fixtures.FakeSchedulerService
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO
import com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SuggestItemRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.suggestItemResponseFromJson
import io.kotest.assertions.throwables.shouldThrow
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.support.TestPropertyProvider
import jakarta.inject.Inject
import java.util.UUID
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.TestInstance
import org.testcontainers.mongodb.MongoDBContainer

/**
 * Runs the whole service over HTTP, with a real MongoDB. Only the other services are mocked, and
 * the `stub` engine answers instead of a model.
 *
 * Tests share the database and the menu cache, so each one uses its own [newRestaurant] and [newUser].
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class BaseSuggestionController : TestPropertyProvider {

  companion object {
    private val mongo: MongoDBContainer by lazy { MongoDBContainer("mongo:7.0").apply { start() } }

    val restaurantService: FakeRestaurantService by lazy { FakeRestaurantService() }

    val schedulerService: FakeSchedulerService by lazy { FakeSchedulerService() }
  }

  override fun getProperties(): MutableMap<String, String> = mutableMapOf(
    "mongodb.uri" to "${mongo.connectionString}/suggestion-service",
    "mongodb.package-names[0]" to
      "com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document",
    "micronaut.http.services.restaurant-service.url" to restaurantService.url,
    "micronaut.http.services.scheduler-service.url" to schedulerService.url,
    "suggestion.llm.provider" to "stub",
  )

  @Inject
  @field:Client("/")
  lateinit var client: HttpClient

  @Inject
  lateinit var repository: SuggestionRepository

  @AfterEach
  fun restoreOtherServices() {
    restaurantService.failing = false
    schedulerService.reset()
  }

  fun newRestaurant(): String = "restaurant-${UUID.randomUUID()}"

  fun newUser(): String = "user-${UUID.randomUUID()}"

  /** Reads the answer with the shared parser, as gateway-service does. */
  fun suggest(user: String, restaurant: String): SuggestionResponseDTO =
    suggestItemResponseFromJson(
      client.toBlocking().retrieve(suggestRequest(user, restaurant)),
    ).result

  fun suggestRequest(user: String, restaurant: String): HttpRequest<String> = HttpRequest.POST(
    SuggestionServiceConfig.SERVICE_PATH,
    SuggestItemRequest(
      SuggestionRequestDTO(user, restaurant, listOf(UserPreferenceDTO("something spicy"))),
    ).toJson(),
  )

  fun feedbackRequest(suggestionId: String, feedback: FeedbackDTO): HttpRequest<String> =
    HttpRequest.POST(
      SuggestionServiceConfig.SERVICE_PATH +
        SuggestionServiceConfig.SUBMIT_FEEDBACK_PATH.replace("{id}", suggestionId),
      SubmitFeedbackRequest(feedback).toJson(),
    )

  /** The status of a [request] that is expected to fail. */
  fun failureOf(request: HttpRequest<*>): HttpStatus = shouldThrow<HttpClientResponseException> {
    client.toBlocking().exchange(request, String::class.java)
  }.status
}
