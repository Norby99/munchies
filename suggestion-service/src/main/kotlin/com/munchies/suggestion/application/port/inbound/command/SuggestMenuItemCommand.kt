package com.munchies.suggestion.application.port.inbound.command

/**
 * Input of [com.munchies.suggestion.application.port.inbound.SuggestMenuItem]: who asks, for
 * which restaurant, and with which free-text preferences.
 */
data class SuggestMenuItemCommand(
  val userId: String,
  val restaurantId: String,
  val userPreferences: List<String>,
)
