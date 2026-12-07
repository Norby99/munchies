package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Request for a menu suggestion. The menu is not sent by the client: suggestion-service fetches
 * it from restaurant-service using [restaurantId].
 */
@JsExport
@Serializable
@SerialName("SuggestionRequestDTO")
data class SuggestionRequestDTO(
  val userId: String,
  val restaurantId: String,
  val userPreferences: List<UserPreferenceDTO>,
)
