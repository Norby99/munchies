package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import dev.langchain4j.data.message.AiMessage
import dev.langchain4j.data.message.UserMessage
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.chat.request.ResponseFormatType
import dev.langchain4j.model.chat.response.ChatResponse
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class LLMSuggestionEngineTest {
  private val fakeRequest = SuggestionRequest(
    user = SuggestionRequestId("test-id"),
    restaurantId = RestaurantId("restaurant-id"),
    menu = listOf(
      MenuItem(
        id = MenuItemId("test-item-id"),
        name = "Pizza",
        description = "Delicious cheese pizza",
        price = 9.99,
      ),
    ),
    userPreferences = listOf(UserPreference("likes spicy food")),
  )

  val codec = LLMCodec()

  val descriptor = EngineDescriptor("ollama", "smollm2:135m", LLMCodec.PROMPT_VERSION)

  val encodedRequest = codec.encode(fakeRequest)

  private fun answer(text: String): ChatResponse =
    ChatResponse.builder().aiMessage(AiMessage.from(text)).build()

  /** The request the model receives from an engine built with [responseFormat]. */
  private fun requestSentWith(responseFormat: ResponseFormat?): ChatRequest {
    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doReturn answer("")
    }
    LLMSuggestionEngine(codec, model, descriptor, responseFormat).suggest(fakeRequest)

    val captor = argumentCaptor<ChatRequest>()
    verify(model).chat(captor.capture())
    return captor.firstValue
  }

  @Test
  fun `Engine sends the encoded prompt with the given response format`() {
    val format = ResponseFormat.builder().type(ResponseFormatType.JSON).build()

    val sent = requestSentWith(format)

    sent.messages() shouldBe listOf(UserMessage.from(encodedRequest))
    sent.responseFormat() shouldBe format
  }

  @Test
  fun `Engine sends the encoded prompt alone when there is no response format`() {
    val sent = requestSentWith(null)

    sent.messages() shouldBe listOf(UserMessage.from(encodedRequest))
    sent.responseFormat() shouldBe null
  }

  @Test
  fun `Engine returns empty suggestion when model doesnt answer`() {
    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doReturn answer("")
    }

    val engine = LLMSuggestionEngine(
      codec = codec,
      model = model,
      descriptor = descriptor,
      responseFormat = null,
    )

    val result = engine.suggest(fakeRequest)

    verify(model).chat(any<ChatRequest>())
    result shouldBe EmptySuggestion
  }

  @Test
  fun `Engine returns malformed suggestion when model malforms answer`() {
    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doReturn answer("malformed response")
    }

    val engine = LLMSuggestionEngine(
      codec = codec,
      model = model,
      descriptor = descriptor,
      responseFormat = null,
    )

    val result = engine.suggest(fakeRequest)

    verify(model).chat(any<ChatRequest>())
    result shouldBe MalformedSuggestion
  }

  @Test
  fun `Engine returns timeout when model isnt reachable`() {
    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doThrow RuntimeException("Model not reachable")
    }

    val engine = LLMSuggestionEngine(
      codec = codec,
      model = model,
      descriptor = descriptor,
      responseFormat = null,
    )

    val result = engine.suggest(fakeRequest)

    verify(model).chat(any<ChatRequest>())
    result shouldBe TimeoutSuggestion
  }

  @Test
  fun `Engine returns correct suggestion when model correctly answers`() {
    val suggestionText = """
      {
        "rationale": "Because it's a good idea",
        "confidence": "HIGH",
        "suggestedMenuItems": [
          {
            "itemId": "test-item-id",
            "reason": "Pizza is gud"
          }
        ]
      }
    """.trimIndent()

    val suggestionResponse = SuggestionResponse(
      rationale = "Because it's a good idea",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(
        SuggestedMenuItem(
          itemId = "test-item-id",
          reason = "Pizza is gud",
        ),
      ),
    )

    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doReturn answer(suggestionText)
    }

    val engine = LLMSuggestionEngine(
      codec = codec,
      model = model,
      descriptor = descriptor,
      responseFormat = null,
    )

    val result = engine.suggest(fakeRequest)

    verify(model).chat(any<ChatRequest>())
    result shouldBe SuggestionSuccess(suggestionResponse)
  }

  private fun suggestFromAnswerWith(vararg itemIds: String): SuggestionEngine.SuggestionResult {
    val items = itemIds.joinToString { """{"itemId": "$it", "reason": "reason"}""" }
    val text = """{"rationale": "why", "confidence": "HIGH", "suggestedMenuItems": [$items]}"""
    val model = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doReturn answer(text)
    }
    return LLMSuggestionEngine(codec, model, descriptor, responseFormat = null).suggest(fakeRequest)
  }

  private fun successSuggesting(vararg itemIds: String) = SuggestionSuccess(
    SuggestionResponse(
      rationale = "why",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = itemIds.map { SuggestedMenuItem(it, "reason") },
    ),
  )

  @Test
  fun `Engine drops the suggested items that are not on the menu`() {
    val result = suggestFromAnswerWith("invented-id", "test-item-id")

    result shouldBe successSuggesting("test-item-id")
  }

  @Test
  fun `Engine returns malformed suggestion when no suggested item is on the menu`() {
    val result = suggestFromAnswerWith("invented-id")

    result shouldBe MalformedSuggestion
  }

  @Test
  fun `Engine keeps an answer that suggests no item at all`() {
    val result = suggestFromAnswerWith()

    result shouldBe successSuggesting()
  }

  @Test
  fun `Engine returns malformed suggestion when the answer is incomplete`() {
    listOf(
      "null",
      "{}",
      """{"rationale": "why", "confidence": "HIGH"}""",
      """{"rationale": "why", "confidence": "HIGH", "suggestedMenuItems": [{}]}""",
      """{"rationale": "why", "confidence": "HIGH", "suggestedMenuItems": [null]}""",
    ).forEach { text ->
      val model = mock<ChatModel> {
        on { chat(any<ChatRequest>()) } doReturn answer(text)
      }

      val result = LLMSuggestionEngine(codec, model, descriptor, null).suggest(fakeRequest)

      withClue(text) { result shouldBe MalformedSuggestion }
    }
  }
}
