package com.munchies.restaurant.domain.valueobject.restaurant

/**
 * What a restaurant cooks, chosen by its manager from a fixed list. The list is closed so that
 * searching by cuisine is exact, and so that the ordering assistant has known values to map a
 * customer's words onto.
 *
 * The names are stored in the database and exposed by the API: adding one is safe, renaming or
 * removing one breaks the restaurants that already use it.
 */
enum class Cuisine {
  ITALIAN,
  PIZZA,
  JAPANESE,
  SUSHI,
  CHINESE,
  INDIAN,
  THAI,
  MEXICAN,
  AMERICAN,
  BURGER,
  GREEK,
  MIDDLE_EASTERN,
  SEAFOOD,
  VEGETARIAN,
  VEGAN,
  DESSERT,
  OTHER,
  ;

  companion object {
    /**
     * The cuisine called [name], exactly as written in this list.
     *
     * @throws IllegalArgumentException if there is none.
     */
    fun of(name: String): Cuisine = requireNotNull(entries.find { it.name == name }) {
      "unknown cuisine: $name"
    }
  }
}
