package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.SubmitFeedback.Result
import com.munchies.suggestion.application.port.inbound.command.SubmitFeedbackCommand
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
import com.munchies.suggestion.domain.port.SuggestionRepository
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class SubmitFeedbackUseCaseTest {

  private val now = Instant.parse("2026-12-07T12:05:00Z")
  private val clock = Clock.fixed(now, ZoneOffset.UTC)

  private val record = SuggestionRecord(
    id = SuggestionRequestId("suggestion-1"),
    userId = UserId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    preferences = listOf(UserPreference("vegan")),
    menuHash = "menu-hash",
    engine = EngineDescriptor("gemini", "gemini-2.5-flash", "v1"),
    outcome = SuggestionOutcome.SUCCESS,
    response = SuggestionResponse(
      rationale = "Vegan",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(SuggestedMenuItem(itemId = "item-1", reason = "Vegan")),
    ),
    attempts = 1,
    latency = Duration.ofMillis(800),
    createdAt = Instant.parse("2026-12-07T12:00:00Z"),
  )

  private fun repositoryWith(stored: SuggestionRecord?): SuggestionRepository = mock {
    on { findById(SuggestionRequestId("suggestion-1")) } doReturn stored
  }

  private fun command(userId: String = "user-1", itemId: String? = null) = SubmitFeedbackCommand(
    suggestionId = "suggestion-1",
    userId = userId,
    signal = FeedbackSignal.Accepted,
    itemId = itemId,
  )

  @Test
  fun `records the feedback, stamped with the current time`() {
    val repository = repositoryWith(record)

    SubmitFeedbackUseCase(
      repository,
      clock,
    ).execute(command(itemId = "item-1")) shouldBe Result.Recorded

    val captor = argumentCaptor<SuggestionRecord>()
    verify(repository).update(captor.capture())
    captor.firstValue.feedback shouldContainExactly listOf(
      Feedback(FeedbackSignal.Accepted, MenuItemId("item-1"), now),
    )
  }

  @Test
  fun `an unknown suggestion is not found`() {
    val repository = repositoryWith(null)

    SubmitFeedbackUseCase(repository, clock).execute(command()) shouldBe Result.SuggestionNotFound
    verify(repository, never()).update(any())
  }

  @Test
  fun `another user's suggestion is reported as not found`() {
    val repository = repositoryWith(record)

    SubmitFeedbackUseCase(repository, clock).execute(command(userId = "user-2")) shouldBe
      Result.SuggestionNotFound
    verify(repository, never()).update(any())
  }

  @Test
  fun `a failed suggestion has nothing to rate`() {
    val failed = record.copy(outcome = SuggestionOutcome.TIMEOUT, response = null)
    val repository = repositoryWith(failed)

    SubmitFeedbackUseCase(repository, clock).execute(command()) shouldBe Result.NothingToRate
    verify(repository, never()).update(any())
  }

  @Test
  fun `an item that was not suggested is refused`() {
    val repository = repositoryWith(record)

    SubmitFeedbackUseCase(
      repository,
      clock,
    ).execute(command(itemId = "item-9")) shouldBe Result.UnknownItem
    verify(repository, never()).update(any())
  }
}
