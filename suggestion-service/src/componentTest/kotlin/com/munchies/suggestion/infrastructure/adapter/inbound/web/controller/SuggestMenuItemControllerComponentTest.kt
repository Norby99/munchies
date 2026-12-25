package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.MENU_ITEM_IDS
import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.UNKNOWN_RESTAURANT
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpStatus
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test

@MicronautTest(environments = ["prod"], transactional = false)
class SuggestMenuItemControllerComponentTest : BaseSuggestionController() {

  @Test
  fun `suggests items of the restaurant's menu and records the suggestion`() {
    val user = newUser()
    val restaurant = newRestaurant()

    val suggestion = suggest(user, restaurant)

    suggestion.suggestedMenuItems.map { it.itemId } shouldBe MENU_ITEM_IDS.take(2)
    val record = repository.findById(SuggestionRequestId(suggestion.suggestionId.shouldNotBeNull()))
      .shouldNotBeNull()
    record.userId.value shouldBe user
    record.restaurantId.value shouldBe restaurant
    record.outcome shouldBe SuggestionOutcome.SUCCESS
    record.engine.provider shouldBe "stub"
  }

  @Test
  fun `answers 404 for an unknown restaurant`() {
    failureOf(suggestRequest(newUser(), UNKNOWN_RESTAURANT)) shouldBe HttpStatus.NOT_FOUND
  }

  @Test
  fun `answers 502 when restaurant-service fails`() {
    restaurantService.failing = true

    failureOf(suggestRequest(newUser(), newRestaurant())) shouldBe HttpStatus.BAD_GATEWAY
  }
}
