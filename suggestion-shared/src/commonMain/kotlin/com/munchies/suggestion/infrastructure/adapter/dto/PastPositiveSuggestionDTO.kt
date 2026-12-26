package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An item that was suggested to the user at a restaurant and that the user rated positively.
 *
 * @property itemId The suggested menu item.
 * @property reason The reason the engine gave when it suggested the item.
 * @property signal The feedback that made it positive: `ACCEPTED` or `RATING`.
 * @property stars The rating, 4 or 5; set only when [signal] is `RATING`.
 * @property suggestedAt When the item was suggested, as an ISO-8601 instant.
 * @property suggestionId The suggestion the item came from.
 */
@JsExport
@Serializable
@SerialName("PastPositiveSuggestionDTO")
data class PastPositiveSuggestionDTO(
  val itemId: String,
  val reason: String,
  val signal: String,
  val stars: Int? = null,
  val suggestedAt: String,
  val suggestionId: String,
)
