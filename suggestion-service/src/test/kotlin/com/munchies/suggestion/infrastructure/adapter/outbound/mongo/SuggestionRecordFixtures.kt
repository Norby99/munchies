package com.munchies.suggestion.infrastructure.adapter.outbound.mongo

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
import java.time.Duration
import java.time.Instant

/** Records shared by the Mongo adapter tests. */
object SuggestionRecordFixtures {
  val createdAt: Instant = Instant.parse("2026-12-07T12:00:00Z")

  /** A successful record carrying every kind of feedback. */
  val succeeded = SuggestionRecord(
    id = SuggestionRequestId("request-1"),
    userId = UserId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    preferences = listOf(UserPreference("vegan"), UserPreference("no nuts")),
    menuHash = "menu-hash",
    engine = EngineDescriptor(
      provider = "gemini",
      model = "gemini-2.5-flash",
      promptVersion = "v1",
    ),
    outcome = SuggestionOutcome.SUCCESS,
    response = SuggestionResponse(
      rationale = "Vegan and nut free",
      confidence = SuggestionConfidence.MEDIUM,
      suggestedMenuItems = listOf(
        SuggestedMenuItem(itemId = "item-1", reason = "Vegan"),
        SuggestedMenuItem(itemId = "item-2", reason = "No nuts"),
      ),
    ),
    attempts = 2,
    latency = Duration.ofMillis(1_250),
    createdAt = createdAt,
    feedback = listOf(
      Feedback(FeedbackSignal.Accepted, MenuItemId("item-1"), createdAt.plusSeconds(60)),
      Feedback(FeedbackSignal.Rejected, MenuItemId("item-2"), createdAt.plusSeconds(61)),
      Feedback(FeedbackSignal.Rating(4), itemId = null, submittedAt = createdAt.plusSeconds(62)),
    ),
  )

  /** A request whose menu could not be fetched: no menu hash, no response, no feedback. */
  val failed = succeeded.copy(
    id = SuggestionRequestId("request-2"),
    menuHash = null,
    outcome = SuggestionOutcome.MENU_UNAVAILABLE,
    response = null,
    feedback = emptyList(),
  )
}
