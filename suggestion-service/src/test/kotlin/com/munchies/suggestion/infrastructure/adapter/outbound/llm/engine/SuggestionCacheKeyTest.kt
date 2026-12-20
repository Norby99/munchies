package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserPreference
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test

class SuggestionCacheKeyTest {

  private val namespace = SuggestionCacheKey.namespace("gemini", "gemini-2.5-flash", "v1")

  private val pizza = MenuItem(MenuItemId("item-1"), "Pizza", "Cheese pizza", 9.99)
  private val salad = MenuItem(MenuItemId("item-2"), "Salad", "Green salad", 5.0)

  private fun request(
    menu: List<MenuItem> = listOf(pizza, salad),
    preferences: List<String> = listOf("vegetarian", "likes spicy food"),
    user: String = "user-1",
    restaurant: String = "restaurant-1",
  ) = SuggestionRequest(
    user = SuggestionRequestId(user),
    restaurantId = RestaurantId(restaurant),
    menu = menu,
    userPreferences = preferences.map { UserPreference(it) },
  )

  private fun key(request: SuggestionRequest = request(), ns: String = namespace) =
    SuggestionCacheKey.of(ns, request)

  @Test
  fun `key is a stable SHA-256 hex digest`() {
    key() shouldMatch Regex("[0-9a-f]{64}")
    key() shouldBe key()
  }

  @Test
  fun `key changes with the provider, the model or the prompt version`() {
    key(ns = SuggestionCacheKey.namespace("ollama", "gemini-2.5-flash", "v1")) shouldNotBe key()
    key(ns = SuggestionCacheKey.namespace("gemini", "gemini-2.5-pro", "v1")) shouldNotBe key()
    key(ns = SuggestionCacheKey.namespace("gemini", "gemini-2.5-flash", "v2")) shouldNotBe key()
  }

  @Test
  fun `key changes with any menu field`() {
    key(request(menu = listOf(pizza.copy(id = MenuItemId("item-9")), salad))) shouldNotBe key()
    key(request(menu = listOf(pizza.copy(name = "Pizza!"), salad))) shouldNotBe key()
    key(request(menu = listOf(pizza.copy(description = "Hot"), salad))) shouldNotBe key()
    key(request(menu = listOf(pizza.copy(price = 10.0), salad))) shouldNotBe key()
    key(request(menu = listOf(pizza))) shouldNotBe key()
  }

  @Test
  fun `key changes with the menu order, since the prompt does`() {
    key(request(menu = listOf(salad, pizza))) shouldNotBe key()
  }

  @Test
  fun `key changes with the preferences`() {
    key(request(preferences = listOf("vegan"))) shouldNotBe key()
    key(request(preferences = listOf())) shouldNotBe key()
  }

  @Test
  fun `key ignores preference case, whitespace, order, duplicates and blanks`() {
    val messy = listOf("  Likes Spicy Food ", "VEGETARIAN", "vegetarian", " ")

    key(request(preferences = messy)) shouldBe key()
  }

  @Test
  fun `key ignores the user and the restaurant id`() {
    key(request(user = "user-2", restaurant = "restaurant-2")) shouldBe key()
  }

  @Test
  fun `field boundaries cannot be shifted to forge the same key`() {
    val split = request(preferences = listOf("ab", "c"))
    val joined = request(preferences = listOf("a", "bc"))

    key(split) shouldNotBe key(joined)
  }

  @Test
  fun `key changes with the previously liked items`() {
    val withPizza = request().copy(previouslyLiked = listOf(pizza))

    key(withPizza) shouldNotBe key()
    key(request().copy(previouslyLiked = listOf(salad))) shouldNotBe key(withPizza)
    key(request().copy(previouslyLiked = listOf(pizza, salad))) shouldNotBe
      key(request().copy(previouslyLiked = listOf(salad, pizza)))
  }
}
