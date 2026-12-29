package com.munchies.suggestion.domain.model.proposal

import java.time.Duration
import java.time.Instant

/** What became of the order a proposal holds for one restaurant. */
sealed interface Placement {
  /**
   * Whether the order can be sent. Never once it exists or may exist: nothing recognises a repeated
   * order, so the customer would get two.
   */
  val canBeSent: Boolean get() = false

  /** The placement as it is at [now]: an answer that took too long will not come. */
  fun at(now: Instant): Placement = this

  /** Not sent yet. */
  data object Proposed : Placement {
    override val canBeSent = true
  }

  /** Being sent since [since]. */
  data class Placing(val since: Instant) : Placement {
    override fun at(now: Instant): Placement = if (now >= since + ANSWER_WITHIN) Unknown else this
  }

  /** The order exists. [totalCents] is at the prices of when it was placed. */
  data class Placed(val orderId: String, val totalCents: Int) : Placement

  /** The order certainly does not exist, for [reason]. */
  data class Refused(val reason: String) : Placement {
    override val canBeSent = true
  }

  /** There was no clear answer: the order may exist. */
  data object Unknown : Placement

  companion object {
    /** Longer than any call can last: after it, the service must have stopped halfway. */
    val ANSWER_WITHIN: Duration = Duration.ofSeconds(60)
  }
}
