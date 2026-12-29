package com.munchies.suggestion.domain.model

/** What this service needs to know of a restaurant to order from it. [cuisines] are names. */
data class Restaurant(
  val id: RestaurantId,
  val name: String,
  val cuisines: List<String> = emptyList(),
)
