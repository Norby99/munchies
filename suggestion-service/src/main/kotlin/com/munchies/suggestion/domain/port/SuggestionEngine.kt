package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse

interface SuggestionEngine {
  /** The provider, model and prompt version this engine answers with; stored on every record. */
  val descriptor: EngineDescriptor

  fun suggest(request: SuggestionRequest): SuggestionResult

  sealed interface SuggestionResult {
    companion object : SuggestionResult {
      data class SuggestionSuccess(val result: SuggestionResponse) : SuggestionResult
      data object EmptySuggestion : SuggestionResult
      data object MalformedSuggestion : SuggestionResult
      data object TimeoutSuggestion : SuggestionResult

      /** The restaurant's menu could not be found, so no suggestion was attempted. */
      data object RestaurantNotFoundSuggestion : SuggestionResult

      /** The restaurant's menu could not be fetched, so no suggestion was attempted. */
      data object MenuUnavailableSuggestion : SuggestionResult
    }
  }
}
