package com.munchies.suggestion.domain.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RestaurantChoiceTest {
  private fun restaurant(name: String, vararg cuisines: String) =
    Restaurant(RestaurantId(name), name, cuisines.toList())

  private fun chosen(found: List<Restaurant>, vararg cuisines: String) =
    RestaurantChoice.among(found, cuisines.toList()).map { it.name }

  private val pizzerias = (1..6).map { restaurant("pizza-$it", "PIZZA") }

  @Test
  fun `keeps the first five in the order found when no cuisine is asked for`() {
    chosen(pizzerias) shouldBe listOf("pizza-1", "pizza-2", "pizza-3", "pizza-4", "pizza-5")
  }

  @Test
  fun `cuisines take turns, so that the first one does not fill all the places`() {
    val found = pizzerias + restaurant("sushi-1", "SUSHI") + restaurant("sushi-2", "SUSHI")

    chosen(found, "PIZZA", "SUSHI") shouldBe
      listOf("pizza-1", "sushi-1", "pizza-2", "sushi-2", "pizza-3")
  }

  @Test
  fun `a cuisine without restaurants leaves its turns to the others`() {
    chosen(pizzerias.take(2), "SUSHI", "PIZZA") shouldBe listOf("pizza-1", "pizza-2")
  }

  @Test
  fun `a restaurant with several cuisines is chosen once`() {
    val found = listOf(restaurant("both", "PIZZA", "SUSHI"), restaurant("sushi-1", "SUSHI"))

    chosen(found, "PIZZA", "SUSHI") shouldBe listOf("both", "sushi-1")
    chosen(found, "PIZZA", "PIZZA") shouldBe listOf("both")
  }

  @Test
  fun `nothing found, nothing chosen`() {
    chosen(emptyList(), "PIZZA") shouldBe emptyList()
  }
}
