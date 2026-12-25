package com.munchies.suggestion.domain.model

data class SuggestionResponse(
  val rationale: String,
  val confidence: SuggestionConfidence,
  val suggestedMenuItems: List<SuggestedMenuItem>,
) {

  /**
   * This response without the suggestions whose item is not on [menu]. The engine's item ids are
   * free text written by a model, so they cannot be trusted to exist.
   */
  fun restrictedTo(menu: List<MenuItem>): SuggestionResponse {
    val onMenu = menu.map { it.id.value }.toSet()
    return copy(suggestedMenuItems = suggestedMenuItems.filter { it.itemId in onMenu })
  }
}
