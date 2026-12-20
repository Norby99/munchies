package com.munchies.suggestion.domain.model

/**
 * How a suggestion request ended, as stored in a [SuggestionRecord]. Mirrors the variants of
 * [com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult] in a persistable form.
 */
enum class SuggestionOutcome {
  SUCCESS,
  EMPTY,
  MALFORMED,
  TIMEOUT,
  RESTAURANT_NOT_FOUND,
  MENU_UNAVAILABLE,
}
