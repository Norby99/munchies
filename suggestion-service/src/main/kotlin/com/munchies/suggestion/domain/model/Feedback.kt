package com.munchies.suggestion.domain.model

import java.time.Instant

/**
 * Explicit feedback of a user on a suggestion, either on the whole answer ([itemId] is null) or
 * on one of the suggested items.
 */
data class Feedback(
  val signal: FeedbackSignal,
  val itemId: MenuItemId?,
  val submittedAt: Instant,
)

/** What the user said about a suggestion: they took it, they turned it down, or they rated it. */
sealed interface FeedbackSignal {
  data object Accepted : FeedbackSignal

  data object Rejected : FeedbackSignal

  data class Rating(val stars: Int) : FeedbackSignal {
    init {
      require(stars in MIN_STARS..MAX_STARS) {
        "A rating must be between $MIN_STARS and $MAX_STARS stars"
      }
    }

    companion object {
      const val MIN_STARS = 1
      const val MAX_STARS = 5
    }
  }
}
