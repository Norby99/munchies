package com.munchies.suggestion.domain.model

import com.munchies.suggestion.domain.model.SuggestionRecord.FeedbackResult
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SuggestionRecordTest {

  private val owner = UserId("user-1")
  private val now = Instant.parse("2026-12-07T12:00:00Z")

  private val response = SuggestionResponse(
    rationale = "Vegan options",
    confidence = SuggestionConfidence.HIGH,
    suggestedMenuItems = listOf(
      SuggestedMenuItem(itemId = "item-1", reason = "Vegan"),
      SuggestedMenuItem(itemId = "item-2", reason = "Light"),
    ),
  )

  private fun record(
    outcome: SuggestionOutcome = SuggestionOutcome.SUCCESS,
    response: SuggestionResponse? = this.response,
    attempts: Int = 1,
    latency: Duration = Duration.ofMillis(800),
  ) = SuggestionRecord(
    id = SuggestionRequestId("request-1"),
    userId = owner,
    restaurantId = RestaurantId("restaurant-1"),
    preferences = listOf(UserPreference("vegan")),
    menuHash = "menu-hash",
    engine = EngineDescriptor(
      provider = "gemini",
      model = "gemini-2.5-flash",
      promptVersion = "v1",
    ),
    outcome = outcome,
    response = response,
    attempts = attempts,
    latency = latency,
    createdAt = now,
  )

  private fun feedback(signal: FeedbackSignal = FeedbackSignal.Accepted, itemId: String? = null) =
    Feedback(signal = signal, itemId = itemId?.let { MenuItemId(it) }, submittedAt = now)

  @Test
  fun `suggested item ids are the ids of the response items`() {
    record().suggestedItemIds shouldBe setOf("item-1", "item-2")
  }

  @Test
  fun `a failed request has no suggested item ids`() {
    record(
      outcome = SuggestionOutcome.TIMEOUT,
      response = null,
    ).suggestedItemIds shouldBe emptySet()
  }

  @Test
  fun `a successful record requires a response`() {
    assertThrows<IllegalArgumentException> { record(response = null) }
  }

  @Test
  fun `a failed record cannot carry a response`() {
    assertThrows<IllegalArgumentException> { record(outcome = SuggestionOutcome.MALFORMED) }
  }

  @Test
  fun `a record needs at least one attempt`() {
    assertThrows<IllegalArgumentException> { record(attempts = 0) }
  }

  @Test
  fun `latency cannot be negative`() {
    assertThrows<IllegalArgumentException> { record(latency = Duration.ofMillis(-1)) }
  }

  @Test
  fun `the owner can give feedback on the whole suggestion`() {
    val entry = feedback(FeedbackSignal.Rating(4))

    val result = record().addFeedback(owner, entry)

    result.shouldBeInstanceOf<FeedbackResult.Added>().record.feedback shouldContainExactly listOf(
      entry,
    )
  }

  @Test
  fun `the owner can give feedback on a suggested item`() {
    val entry = feedback(FeedbackSignal.Rejected, itemId = "item-2")

    val result = record().addFeedback(owner, entry)

    result.shouldBeInstanceOf<FeedbackResult.Added>().record.feedback shouldContainExactly listOf(
      entry,
    )
  }

  @Test
  fun `feedback is appended, keeping earlier entries`() {
    val first = feedback(FeedbackSignal.Accepted, itemId = "item-1")
    val second = feedback(FeedbackSignal.Rejected, itemId = "item-1")
    val withFirst = record().addFeedback(
      owner,
      first,
    ).shouldBeInstanceOf<FeedbackResult.Added>().record

    val result = withFirst.addFeedback(owner, second)

    result.shouldBeInstanceOf<FeedbackResult.Added>().record.feedback shouldContainExactly
      listOf(first, second)
  }

  @Test
  fun `another user cannot give feedback`() {
    record().addFeedback(UserId("user-2"), feedback()) shouldBe FeedbackResult.NotOwner
  }

  @Test
  fun `a failed request cannot receive feedback`() {
    record(
      outcome = SuggestionOutcome.TIMEOUT,
      response = null,
    ).addFeedback(owner, feedback()) shouldBe
      FeedbackResult.NothingToRate
  }

  @Test
  fun `feedback on an item that was not suggested is refused`() {
    record().addFeedback(owner, feedback(itemId = "item-9")) shouldBe FeedbackResult.UnknownItem
  }

  @Test
  fun `a rating must be between one and five stars`() {
    assertThrows<IllegalArgumentException> { FeedbackSignal.Rating(0) }
    assertThrows<IllegalArgumentException> { FeedbackSignal.Rating(6) }
    FeedbackSignal.Rating(1).stars shouldBe 1
    FeedbackSignal.Rating(5).stars shouldBe 5
  }
}
