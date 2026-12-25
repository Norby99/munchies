package com.munchies.suggestion.domain.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SuggestionResponseTest {
  private val pizza = MenuItem(MenuItemId("pizza-id"), "Pizza", "Cheese pizza", 9.99)
  private val soup = MenuItem(MenuItemId("soup-id"), "Soup", "Tomato soup", 5.50)

  private fun responseSuggesting(vararg itemIds: String) = SuggestionResponse(
    rationale = "rationale",
    confidence = SuggestionConfidence.HIGH,
    suggestedMenuItems = itemIds.map { SuggestedMenuItem(it, "reason for $it") },
  )

  @Test
  fun `restrictedTo keeps the items on the menu in their order`() {
    val response = responseSuggesting("soup-id", "pizza-id")

    response.restrictedTo(listOf(pizza, soup)) shouldBe response
  }

  @Test
  fun `restrictedTo drops the items that are not on the menu`() {
    val response = responseSuggesting("invented-id", "soup-id", "other-invented-id")

    response.restrictedTo(listOf(pizza, soup)) shouldBe responseSuggesting("soup-id")
  }
}
