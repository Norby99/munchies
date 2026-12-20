package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.repository

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.Feedback
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.UserPreference
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.context.ApplicationContext
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.mongodb.MongoDBContainer

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MongoSuggestionRepositoryIntegrationTest {

  companion object {
    @Container
    @JvmStatic
    private val mongo = MongoDBContainer("mongo:7.0")
  }

  private lateinit var context: ApplicationContext
  private lateinit var repository: MongoSuggestionRepository

  private val start = Instant.parse("2026-12-07T12:00:00Z")

  private fun record(
    id: String,
    user: String = "user-1",
    minutesLater: Long = 0,
    restaurant: String = "restaurant-1",
  ) = SuggestionRecord(
    id = SuggestionRequestId(id),
    userId = UserId(user),
    restaurantId = RestaurantId(restaurant),
    preferences = listOf(UserPreference("vegan")),
    menuHash = "menu-hash",
    engine = EngineDescriptor(
      provider = "gemini",
      model = "gemini-2.5-flash",
      promptVersion = "v1",
    ),
    outcome = SuggestionOutcome.SUCCESS,
    response = SuggestionResponse(
      rationale = "Vegan",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(SuggestedMenuItem(itemId = "item-1", reason = "Vegan")),
    ),
    attempts = 1,
    latency = Duration.ofMillis(500),
    createdAt = start.plusSeconds(minutesLater * 60),
  )

  @BeforeAll
  fun setup() {
    context = ApplicationContext.run(
      mapOf(
        "mongodb.uri" to "${mongo.connectionString}/suggestion-service",
        "mongodb.package-names[0]" to
          "com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document",
      ),
      "prod",
    )
    repository = context.getBean(MongoSuggestionRepository::class.java)
  }

  @AfterEach
  fun cleanup() {
    context.getBean(MongoCrudSuggestionRepository::class.java).deleteAll()
  }

  @AfterAll
  fun tearDown() {
    context.close()
  }

  @Test
  fun `saves and retrieves a record by id`() {
    val record = record("request-1")

    repository.save(record)

    repository.findById(SuggestionRequestId("request-1")) shouldBe record
  }

  @Test
  fun `saving a record with an existing id replaces it`() {
    repository.save(record("request-1"))
    val retried = record("request-1").copy(attempts = 3)

    repository.save(retried)

    repository.findById(SuggestionRequestId("request-1")) shouldBe retried
    context.getBean(MongoCrudSuggestionRepository::class.java).count() shouldBe 1L
  }

  @Test
  fun `update stores the appended feedback`() {
    val record = record("request-1")
    repository.save(record)
    val withFeedback = record.copy(
      feedback = listOf(
        Feedback(FeedbackSignal.Accepted, MenuItemId("item-1"), start),
        Feedback(FeedbackSignal.Rating(5), itemId = null, submittedAt = start),
      ),
    )

    repository.update(withFeedback)

    repository.findById(record.id) shouldBe withFeedback
  }

  @Test
  fun `findByUser returns the latest records of the user, newest first`() {
    repository.save(record("old", minutesLater = 0))
    repository.save(record("new", minutesLater = 2))
    repository.save(record("middle", minutesLater = 1))
    repository.save(record("other-user", user = "user-2", minutesLater = 3))

    repository.findByUser(UserId("user-1"), limit = 2).map { it.id.value } shouldContainExactly
      listOf("new", "middle")
  }

  @Test
  fun `findByUserAndRestaurant returns the latest records of the user at the restaurant`() {
    repository.save(record("old", minutesLater = 0))
    repository.save(record("new", minutesLater = 2))
    repository.save(record("other-restaurant", minutesLater = 3, restaurant = "restaurant-2"))
    repository.save(record("other-user", user = "user-2", minutesLater = 4))

    repository
      .findByUserAndRestaurant(UserId("user-1"), RestaurantId("restaurant-1"), limit = 5)
      .map { it.id.value } shouldContainExactly listOf("new", "old")
  }

  @Test
  fun `delete removes the record`() {
    val record = record("request-1")
    repository.save(record)

    repository.delete(record)

    repository.findById(record.id).shouldBeNull()
  }
}
