package com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.CodecSuccess
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.MalformedCodecResult
import com.munchies.suggestion.domain.port.JsonParser
import com.munchies.suggestion.domain.port.JsonParser.JsonParserResult.Companion.JsonParserSuccess
import com.munchies.suggestion.domain.port.JsonParser.JsonParserResult.Companion.MalformedJsonParserResult
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeEmpty
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class LLMCodecTest {

  @Test
  fun `Codec invokes parser when decoding raw`() {
    val parser = mock<JsonParser<SuggestionResponse>> {
      on { parse(any()) } doReturn MalformedJsonParserResult
    }

    val codec = LLMCodec(parser)
    codec.decode("raw response")

    verify(parser).parse(any())
  }

  @Test
  fun `Codec returns success when successfully decoding raw`() {
    val response = SuggestionResponse(
      rationale = "test rationale",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(),
    )

    val parser = mock<JsonParser<SuggestionResponse>> {
      on { parse(any()) } doReturn JsonParserSuccess(response)
    }

    val codec = LLMCodec(parser)
    val result = codec.decode("raw response")

    result shouldBe CodecSuccess(response)
  }

  @Test
  fun `Codec returns failure when raw is malformed`() {
    val parser = mock<JsonParser<SuggestionResponse>> {
      on { parse(any()) } doReturn MalformedJsonParserResult
    }

    val codec = LLMCodec(parser)
    val result = codec.decode("raw response")

    result shouldBe MalformedCodecResult
  }

  @Test
  fun `Codec returns malformed when raw is malformed`() {
    val codec = LLMCodec()
    val result = codec.decode("raw response")

    result shouldBe MalformedCodecResult
  }

  private val request = SuggestionRequest(
    user = SuggestionRequestId("user-id"),
    restaurantId = RestaurantId("restaurant-id"),
    menu = listOf(
      MenuItem(MenuItemId("item-1"), "Pizza", "Cheese pizza", 9.99),
      MenuItem(MenuItemId("item-2"), "Salad", "Green salad", 5.0),
    ),
    userPreferences = listOf(UserPreference("likes spicy food"), UserPreference("vegetarian")),
  )

  @Test
  fun `Codec returns not-empty encoded raw`() {
    LLMCodec().encode(request).shouldNotBeEmpty()
  }

  @Test
  fun `Prompt asks for string item ids`() {
    val prompt = LLMCodec().encode(request)

    prompt shouldContain "\"itemId\": \"<id of a menu item"
    prompt shouldNotContain "<integer>"
  }

  @Test
  fun `Prompt renders the menu as JSON, not as toString`() {
    val prompt = LLMCodec().encode(request)

    prompt shouldContain
      """{"id":"item-1","name":"Pizza","description":"Cheese pizza","price":9.99}"""
    prompt shouldNotContain "MenuItem("
  }

  @Test
  fun `Prompt carries the version and the preferences`() {
    val prompt = LLMCodec().encode(request)

    prompt shouldContain "Prompt version: ${LLMCodec.PROMPT_VERSION}"
    prompt shouldContain "likes spicy food; vegetarian"
  }

  @Test
  fun `Prompt has no previously liked section without history`() {
    LLMCodec().encode(request) shouldNotContain "PREVIOUSLY LIKED"
  }

  @Test
  fun `Prompt lists the previously liked items between the menu and the user context`() {
    val prompt = LLMCodec().encode(request.copy(previouslyLiked = listOf(request.menu[1])))

    prompt shouldContain "### PREVIOUSLY LIKED HERE"
    prompt shouldContain "- item-2: Salad"
    (prompt.indexOf("### MENU") < prompt.indexOf("### PREVIOUSLY LIKED HERE")) shouldBe true
    (prompt.indexOf("### PREVIOUSLY LIKED HERE") < prompt.indexOf("### USER CONTEXT")) shouldBe true
  }

  @Test
  fun `Prompt keeps the same prefix up to the menu with and without history`() {
    val plain = LLMCodec().encode(request)
    val withHistory = LLMCodec().encode(request.copy(previouslyLiked = listOf(request.menu[0])))
    val prefixEnd = plain.indexOf("### USER CONTEXT")

    withHistory.startsWith(plain.substring(0, prefixEnd - 1)) shouldBe true
  }
}
