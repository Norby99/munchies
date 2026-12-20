package com.munchies.suggestion.domain.model

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Test

class PastPositiveSuggestionTest {

  private val now = Instant.parse("2026-12-07T12:00:00Z")

  private fun record(
    id: String = "request-1",
    createdAt: Instant = now,
    items: List<String> = listOf("item-1", "item-2"),
    feedback: List<Feedback> = emptyList(),
    outcome: SuggestionOutcome = SuggestionOutcome.SUCCESS,
  ) = SuggestionRecord(
    id = SuggestionRequestId(id),
    userId = UserId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    preferences = emptyList(),
    menuHash = "menu-hash",
    engine = EngineDescriptor("gemini", "gemini-2.5-flash", "v2"),
    outcome = outcome,
    response = if (outcome == SuggestionOutcome.SUCCESS) {
      SuggestionResponse(
        rationale = "test",
        confidence = SuggestionConfidence.HIGH,
        suggestedMenuItems = items.map { SuggestedMenuItem(itemId = it, reason = "reason $it") },
      )
    } else {
      null
    },
    attempts = 1,
    latency = Duration.ZERO,
    createdAt = createdAt,
    feedback = feedback,
  )

  private fun on(item: String?, signal: FeedbackSignal, afterSeconds: Long) =
    Feedback(signal, item?.let { MenuItemId(it) }, now.plusSeconds(afterSeconds))

  private fun List<PastPositiveSuggestion>.ids() = map { it.itemId.value }

  @Test
  fun `accepted and ratings of four or five stars are positive, the rest is not`() {
    FeedbackSignal.Accepted.isPositive shouldBe true
    FeedbackSignal.Rejected.isPositive shouldBe false
    (1..5).map { FeedbackSignal.Rating(it).isPositive } shouldContainExactly
      listOf(false, false, false, true, true)
  }

  @Test
  fun `items without feedback are not positive`() {
    record().positiveItems().shouldBeEmpty()
  }

  @Test
  fun `a failed request has no positive items`() {
    record(outcome = SuggestionOutcome.TIMEOUT).positiveItems().shouldBeEmpty()
  }

  @Test
  fun `positive feedback on the whole suggestion makes every suggested item positive`() {
    val positive = record(feedback = listOf(on(null, FeedbackSignal.Rating(5), 1))).positiveItems()

    positive.ids() shouldContainExactly listOf("item-1", "item-2")
    positive.first().reason shouldBe "reason item-1"
    positive.first().signal shouldBe FeedbackSignal.Rating(5)
    positive.first().suggestedAt shouldBe now
    positive.first().suggestionId shouldBe SuggestionRequestId("request-1")
  }

  @Test
  fun `the latest feedback on an item wins`() {
    val record = record(
      feedback = listOf(
        on("item-1", FeedbackSignal.Accepted, 1),
        on("item-1", FeedbackSignal.Rejected, 2),
        on("item-2", FeedbackSignal.Rejected, 3),
        on("item-2", FeedbackSignal.Rating(4), 4),
      ),
    )

    record.positiveItems().ids() shouldContainExactly listOf("item-2")
  }

  @Test
  fun `feedback on an item overrides feedback on the whole suggestion, whatever the order`() {
    val record = record(
      feedback = listOf(
        on("item-1", FeedbackSignal.Rejected, 1),
        on(null, FeedbackSignal.Accepted, 2),
      ),
    )

    record.positiveItems().ids() shouldContainExactly listOf("item-2")
  }

  @Test
  fun `history keeps one entry per item, from its most recent suggestion, newest first`() {
    val older = record(
      id = "request-1",
      createdAt = now,
      items = listOf("item-1", "item-2"),
      feedback = listOf(on(null, FeedbackSignal.Accepted, 1)),
    )
    val newer = record(
      id = "request-2",
      createdAt = now.plusSeconds(3_600),
      items = listOf("item-2", "item-3"),
      feedback = listOf(on("item-2", FeedbackSignal.Accepted, 3_601)),
    )

    val history = PastPositiveSuggestion.fromHistory(listOf(older, newer))

    history.ids() shouldContainExactly listOf("item-2", "item-1")
    history.first().suggestionId shouldBe SuggestionRequestId("request-2")
  }
}
