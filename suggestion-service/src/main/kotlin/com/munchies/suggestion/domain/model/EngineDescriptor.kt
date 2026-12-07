package com.munchies.suggestion.domain.model

/**
 * Which engine produced a suggestion: the LLM provider, its model and the prompt version.
 * Stored on every [SuggestionRecord], so answers and feedback can be compared across models and
 * prompt versions.
 */
data class EngineDescriptor(
  val provider: String,
  val model: String,
  val promptVersion: String,
)
