package com.munchies.suggestion.domain.model

/** Chooses the restaurants whose menus are offered for one proposal. */
object RestaurantChoice {
  /** Every restaurant adds its menu to the prompt, and calls to restaurant-service. */
  const val MAX_RESTAURANTS = 5

  /**
   * At most [MAX_RESTAURANTS] of [found], which is in order of preference. The requested [cuisines]
   * take turns, each picking its next restaurant: otherwise a customer who wants pizza and sushi
   * could be offered pizzerias only.
   */
  fun among(found: List<Restaurant>, cuisines: List<String>): List<Restaurant> {
    if (cuisines.isEmpty()) return found.take(MAX_RESTAURANTS)
    val chosen = linkedSetOf<Restaurant>()
    do {
      val before = chosen.size
      cuisines.forEach { cuisine ->
        if (chosen.size < MAX_RESTAURANTS) {
          found.firstOrNull { cuisine in it.cuisines && it !in chosen }?.let(chosen::add)
        }
      }
    } while (chosen.size > before)
    return chosen.toList()
  }
}
