package com.munchies.suggestion.domain.model

import java.time.Instant

/**
 * An item the engine suggested to a user that the user then rated positively: accepted, or rated
 * [MIN_POSITIVE_STARS] stars or more (see [FeedbackSignal.isPositive]).
 *
 * The user's past positive suggestions for a restaurant are what personalises the next suggestion
 * there: they are listed by the past-positive-suggestions endpoint and fed back into the prompt.
 *
 * @property itemId The suggested menu item.
 * @property reason The reason the engine gave when it suggested the item.
 * @property signal The feedback that made the item positive (the most recent one that applies).
 * @property suggestedAt When the suggestion was made.
 * @property suggestionId The suggestion the item came from.
 */
data class PastPositiveSuggestion(
  val itemId: MenuItemId,
  val reason: String,
  val signal: FeedbackSignal,
  val suggestedAt: Instant,
  val suggestionId: SuggestionRequestId,
) {
  companion object {
    /** A rating of at least this many stars counts as positive feedback. */
    const val MIN_POSITIVE_STARS = 4

    /**
     * The positive items of [records], newest suggestion first, one entry per item: when an item
     * was liked in several suggestions, only the most recent one is kept.
     *
     * [records] may come in any order and may mix users and restaurants: filtering by user and
     * restaurant is the caller's (the repository query's) job.
     */
    fun fromHistory(records: List<SuggestionRecord>): List<PastPositiveSuggestion> = records
      .flatMap { it.positiveItems() }
      .sortedByDescending { it.suggestedAt }
      .distinctBy { it.itemId }
  }
}

/** Whether this signal says the user liked what was suggested. */
val FeedbackSignal.isPositive: Boolean
  get() = when (this) {
    FeedbackSignal.Accepted -> true
    FeedbackSignal.Rejected -> false
    is FeedbackSignal.Rating -> stars >= PastPositiveSuggestion.MIN_POSITIVE_STARS
  }
