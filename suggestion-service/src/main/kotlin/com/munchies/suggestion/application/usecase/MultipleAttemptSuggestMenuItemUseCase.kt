package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess

/**
 * Retries [useCase] up to [maxAttempts] times until it succeeds. A missing restaurant is final and
 * is never retried; every other failure (engine errors, menu temporarily unavailable) is.
 */
class MultipleAttemptSuggestMenuItemUseCase(
  val useCase: SuggestMenuItem,
  private val maxAttempts: Int = 3,
) : SuggestMenuItem {
  init {
    assert(maxAttempts > 0)
  }

  override fun execute(command: SuggestMenuItemCommand): SuggestionResult {
    var attempts = 0
    var result: SuggestionResult
    do {
      result = useCase.execute(command)
      attempts++
    } while (result.isRetryable() && attempts < maxAttempts)
    return result
  }

  private fun SuggestionResult.isRetryable(): Boolean =
    this !is SuggestionSuccess && this !is RestaurantNotFoundSuggestion
}
