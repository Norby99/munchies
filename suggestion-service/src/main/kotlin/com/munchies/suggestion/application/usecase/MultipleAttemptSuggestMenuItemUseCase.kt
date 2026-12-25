package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import java.time.Clock
import java.time.Duration

/**
 * Retries [useCase] up to [maxAttempts] times until it succeeds. A missing restaurant is final and
 * is never retried; every other failure (engine errors, menu temporarily unavailable) is.
 *
 * No new attempt starts once [retryWindow] has passed since the request arrived: the gateway stops
 * waiting after 45 s, so later answers would be paid for and never read. The first attempt always
 * runs, and an attempt already started is not interrupted.
 *
 * Every attempt gets the same command, numbered through [SuggestMenuItemCommand.attempt], so all
 * attempts of one request share its suggestion id and are recorded as a single record.
 */
class MultipleAttemptSuggestMenuItemUseCase(
  val useCase: SuggestMenuItem,
  private val maxAttempts: Int = 3,
  private val clock: Clock = Clock.systemUTC(),
  private val retryWindow: Duration = DEFAULT_RETRY_WINDOW,
) : SuggestMenuItem {
  init {
    assert(maxAttempts > 0)
  }

  override fun execute(command: SuggestMenuItemCommand): SuggestionResult {
    var attempts = 0
    var result: SuggestionResult
    do {
      attempts++
      result = useCase.execute(command.copy(attempt = attempts))
    } while (result.isRetryable() && attempts < maxAttempts && command.isWithinRetryWindow())
    return result
  }

  private fun SuggestMenuItemCommand.isWithinRetryWindow(): Boolean =
    Duration.between(requestedAt, clock.instant()) < retryWindow

  private fun SuggestionResult.isRetryable(): Boolean =
    this !is SuggestionSuccess && this !is RestaurantNotFoundSuggestion

  companion object {
    /** Together with the 30 s model timeout, keeps a request under the gateway's 45 s. */
    val DEFAULT_RETRY_WINDOW: Duration = Duration.ofSeconds(10)
  }
}
