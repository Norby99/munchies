package com.munchies.suggestion.domain.model

import com.munchies.commons.AggregateRoot
import java.time.Duration
import java.time.Instant

/**
 * One suggestion request and what came of it: the data point stored for every request.
 *
 * Records are the history the service learns from: they are the source of the user's taste
 * profile, of the evaluation metrics per model and prompt version, and of the audit trail. The id
 * is the id of the [SuggestionRequest], and it is what the client sends back with its [Feedback].
 *
 * @property menuHash Hash of the menu the engine was given; null when the menu could not be fetched.
 * @property response The engine's answer; present if and only if [outcome] is
 * [SuggestionOutcome.SUCCESS].
 * @property attempts How many times the request was tried before reaching [outcome].
 * @property latency Time spent on the request, across all attempts.
 */
data class SuggestionRecord(
  override val id: SuggestionRequestId,
  val userId: UserId,
  val restaurantId: RestaurantId,
  val preferences: List<UserPreference>,
  val menuHash: String?,
  val engine: EngineDescriptor,
  val outcome: SuggestionOutcome,
  val response: SuggestionResponse?,
  val attempts: Int,
  val latency: Duration,
  val createdAt: Instant,
  val feedback: List<Feedback> = emptyList(),
) : AggregateRoot<SuggestionRequestId>(id = id) {

  init {
    require(attempts > 0) { "A record needs at least one attempt" }
    require(!latency.isNegative) { "Latency cannot be negative" }
    require((outcome == SuggestionOutcome.SUCCESS) == (response != null)) {
      "A response is stored if and only if the suggestion succeeded"
    }
  }

  /** Ids of the items the engine suggested; empty unless the request succeeded. */
  val suggestedItemIds: Set<String>
    get() = response?.suggestedMenuItems?.map { it.itemId }?.toSet().orEmpty()

  /**
   * The suggested items the user currently likes, in the order the engine suggested them.
   *
   * For every suggested item, the feedback that applies to it is the most recent entry about the
   * item itself or, when there is none, the most recent entry about the whole suggestion: feedback
   * on an item is more specific, so it overrides whole-answer feedback whatever their order. The
   * item is positive when that feedback is (see [isPositive]); items without any feedback are not.
   * A failed request has no suggested items, so it has no positive ones.
   */
  fun positiveItems(): List<PastPositiveSuggestion> {
    val suggested = response?.suggestedMenuItems ?: return emptyList()
    val latestOnWhole = feedback.filter { it.itemId == null }.maxByOrNull { it.submittedAt }
    return suggested.mapNotNull { item ->
      val latestOnItem = feedback
        .filter { it.itemId?.value == item.itemId }
        .maxByOrNull { it.submittedAt }
      val applying = latestOnItem ?: latestOnWhole
      applying?.takeIf { it.signal.isPositive }?.let {
        PastPositiveSuggestion(
          itemId = MenuItemId(item.itemId),
          reason = item.reason,
          signal = it.signal,
          suggestedAt = createdAt,
          suggestionId = id,
        )
      }
    }
  }

  /**
   * Appends [entry] on behalf of [by]. Only the user the suggestion was made for may give
   * feedback, only on a successful suggestion, and only on an item that was actually suggested.
   * Earlier feedback is kept: the most recent entry is the user's current opinion.
   */
  fun addFeedback(by: UserId, entry: Feedback): FeedbackResult = when {
    by != userId -> FeedbackResult.NotOwner
    response == null -> FeedbackResult.NothingToRate
    entry.itemId != null && entry.itemId.value !in suggestedItemIds -> FeedbackResult.UnknownItem
    else -> FeedbackResult.Added(copy(feedback = feedback + entry))
  }

  /** Result of [addFeedback]. */
  sealed interface FeedbackResult {
    /** The feedback was appended; [record] is the updated aggregate to persist. */
    data class Added(val record: SuggestionRecord) : FeedbackResult

    /** The suggestion belongs to another user. */
    data object NotOwner : FeedbackResult

    /** The request failed, so there is no suggestion to give feedback on. */
    data object NothingToRate : FeedbackResult

    /** The item was not among the suggested ones. */
    data object UnknownItem : FeedbackResult
  }
}
