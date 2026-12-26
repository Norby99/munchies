package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A suggestion as returned to the client.
 *
 * @property suggestionId Id of the suggestion request, to send back with feedback on it. Optional
 * so that payloads without it (older services, cached test fixtures) still decode.
 */
@JsExport
@Serializable
@SerialName("SuggestionResponseDTO")
data class SuggestionResponseDTO(
  val rationale: String,
  val confidence: SuggestionConfidenceDTO,
  val suggestedMenuItems: List<SuggestedMenuItemDTO>,
  val suggestionId: String? = null,
)
