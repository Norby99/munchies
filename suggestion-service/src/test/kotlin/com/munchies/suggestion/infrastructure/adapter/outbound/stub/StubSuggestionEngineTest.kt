package com.munchies.suggestion.infrastructure.adapter.outbound.stub

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class StubSuggestionEngineTest {
  private val engine = StubSuggestionEngine()

  private fun requestWithMenu(vararg itemIds: String) = SuggestionRequest(
    user = UserId("user-id"),
    restaurantId = RestaurantId("restaurant-id"),
    menu = itemIds.map { MenuItem(MenuItemId(it), "name of $it", "description", 5.0) },
    userPreferences = emptyList(),
  )

  @Test
  fun `suggests the first two items of the menu with low confidence`() {
    val response = engine.suggest(requestWithMenu("first", "second", "third"))
      .shouldBeInstanceOf<SuggestionSuccess>().result

    response.suggestedMenuItems.map { it.itemId } shouldBe listOf("first", "second")
    response.confidence shouldBe SuggestionConfidence.LOW
  }

  @Test
  fun `suggests the only item of a menu that has just one`() {
    val response = engine.suggest(requestWithMenu("only"))
      .shouldBeInstanceOf<SuggestionSuccess>().result

    response.suggestedMenuItems.map { it.itemId } shouldBe listOf("only")
  }

  @Test
  fun `has nothing to suggest on an empty menu`() {
    engine.suggest(requestWithMenu()) shouldBe EmptySuggestion
  }

  @Test
  fun `gives the same answer to the same request`() {
    val request = requestWithMenu("first", "second")

    engine.suggest(request) shouldBe engine.suggest(request)
  }

  @Test
  fun `is recognisable in the history`() {
    engine.descriptor shouldBe EngineDescriptor("stub", "none", "none")
  }
}
