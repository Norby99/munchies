package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.fixtures.FakeRestaurantService.Companion.MENU_ITEM_IDS
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.getPastPositiveSuggestionsResponseFromJson
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test

@MicronautTest(environments = ["prod"], transactional = false)
class FeedbackControllerComponentTest : BaseSuggestionController() {

  private fun pastPositives(user: String, restaurant: String): List<PastPositiveSuggestionDTO> {
    val path = SuggestionServiceConfig.PAST_POSITIVE_SUGGESTIONS_PATH
      .replace("{restaurantId}", restaurant)
    val json = client.toBlocking().retrieve(
      HttpRequest.GET<Any>(
        "${SuggestionServiceConfig.SERVICE_PATH}$path?" +
          "${SuggestionServiceConfig.USER_ID_QUERY}=$user",
      ),
    )
    return getPastPositiveSuggestionsResponseFromJson(json).result
  }

  @Test
  fun `lists an accepted item among the user's past positive suggestions`() {
    val user = newUser()
    val restaurant = newRestaurant()
    val suggestionId = suggest(user, restaurant).suggestionId.shouldNotBeNull()
    val accepted = MENU_ITEM_IDS.first()

    val response = client.toBlocking().exchange(
      feedbackRequest(suggestionId, FeedbackDTO(user, "ACCEPTED", itemId = accepted)),
      String::class.java,
    )

    response.status shouldBe HttpStatus.OK
    pastPositives(user, restaurant).map { it.itemId to it.suggestionId } shouldBe
      listOf(accepted to suggestionId)
  }

  @Test
  fun `answers 404 to feedback from another user and records nothing`() {
    val user = newUser()
    val restaurant = newRestaurant()
    val suggestionId = suggest(user, restaurant).suggestionId.shouldNotBeNull()

    failureOf(
      feedbackRequest(suggestionId, FeedbackDTO(newUser(), "ACCEPTED")),
    ) shouldBe HttpStatus.NOT_FOUND
    pastPositives(user, restaurant).shouldBeEmpty()
  }
}
