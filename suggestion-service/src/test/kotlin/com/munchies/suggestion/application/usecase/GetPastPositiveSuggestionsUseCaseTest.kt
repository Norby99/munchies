package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.Feedback
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class GetPastPositiveSuggestionsUseCaseTest {

  private val now = Instant.parse("2026-12-07T12:00:00Z")

  private val liked = SuggestionRecord(
    id = SuggestionRequestId("request-1"),
    userId = UserId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    preferences = emptyList(),
    menuHash = "menu-hash",
    engine = EngineDescriptor("gemini", "gemini-2.5-flash", "v2"),
    outcome = SuggestionOutcome.SUCCESS,
    response = SuggestionResponse(
      rationale = "test",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(
        SuggestedMenuItem(itemId = "item-1", reason = "Vegan"),
        SuggestedMenuItem(itemId = "item-2", reason = "Light"),
      ),
    ),
    attempts = 1,
    latency = Duration.ZERO,
    createdAt = now,
    feedback = listOf(Feedback(FeedbackSignal.Accepted, itemId = null, submittedAt = now)),
  )

  @Test
  fun `reads the latest records of the user at the restaurant and keeps the positive items`() {
    val repository = mock<SuggestionRepository> {
      on {
        findByUserAndRestaurant(UserId("user-1"), RestaurantId("restaurant-1"), limit = 7)
      } doReturn listOf(liked)
    }

    GetPastPositiveSuggestionsUseCase(repository, historyLimit = 7)
      .execute("user-1", "restaurant-1")
      .map { it.itemId.value } shouldContainExactly listOf("item-1", "item-2")
  }

  @Test
  fun `returns an empty list when the user has no history there`() {
    GetPastPositiveSuggestionsUseCase(mock()).execute("user-1", "restaurant-1").shouldBeEmpty()
  }
}
