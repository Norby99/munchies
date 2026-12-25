package com.munchies.suggestion.infrastructure.adapter.outbound.stub

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess

/**
 * Suggests the first items of the menu, without any model: same request, same answer.
 *
 * For automated tests and offline work, where calling a real model would be slow, paid for or
 * unpredictable. It ignores the user's preferences, so it says nothing about suggestion quality.
 * Its answers and its [descriptor] name it as a stub, so they are not mistaken for real ones.
 */
class StubSuggestionEngine : SuggestionEngine {
  override val descriptor = EngineDescriptor(
    provider = "stub",
    model = "none",
    promptVersion = "none",
  )

  override fun suggest(request: SuggestionRequest): SuggestionResult {
    if (request.menu.isEmpty()) return EmptySuggestion
    return SuggestionSuccess(
      SuggestionResponse(
        rationale = "Stub suggestion: the first items of the menu",
        confidence = SuggestionConfidence.LOW,
        suggestedMenuItems = request.menu.take(MAX_ITEMS).map {
          SuggestedMenuItem(itemId = it.id.value, reason = "Stub suggestion")
        },
      ),
    )
  }

  private companion object {
    const val MAX_ITEMS = 2
  }
}
