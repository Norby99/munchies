package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMSuggestionEngine
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.ollama.OllamaChatModel
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micronaut.context.ApplicationContext
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class LlmEngineBeansTest {
  private val beans = LlmEngineBeans()

  private fun props(block: LlmProperties.() -> Unit = {}) = LlmProperties().apply(block)

  @Test
  fun `Ollama factory builds an Ollama model`() {
    beans.ollamaChatModel(props()).shouldBeInstanceOf<OllamaChatModel>()
  }

  @Test
  fun `Gemini factory builds a Gemini model when the key is set`() {
    val model = beans.geminiChatModel(props { gemini.apiKey = "test-key" })

    model.shouldBeInstanceOf<GoogleAiGeminiChatModel>()
  }

  @Test
  fun `Gemini factory fails fast without a key and never prints it`() {
    val error = shouldThrow<IllegalStateException> {
      beans.geminiChatModel(props { gemini.apiKey = " " })
    }

    error.message!! shouldNotContain "test-key"
  }

  @Test
  fun `Engine is built from the model and the codec`() {
    val engine = beans.getLlmEngine(mock<ChatModel>(), LLMCodec())

    engine.shouldBeInstanceOf<LLMSuggestionEngine>()
  }

  @Test
  fun `Ollama provider selects the Ollama model bean`() {
    ApplicationContext.run(mapOf("suggestion.llm.provider" to "ollama")).use { ctx ->
      ctx.getBean(ChatModel::class.java).shouldBeInstanceOf<OllamaChatModel>()
    }
  }

  @Test
  fun `Gemini provider selects the Gemini model bean`() {
    val config =
      mapOf("suggestion.llm.provider" to "gemini", "suggestion.llm.gemini.api-key" to "test-key")

    ApplicationContext.run(config).use { ctx ->
      ctx.getBean(ChatModel::class.java).shouldBeInstanceOf<GoogleAiGeminiChatModel>()
    }
  }

  @Test
  fun `Properties are bound from the suggestion llm block`() {
    val config = mapOf(
      "suggestion.llm.provider" to "ollama",
      "suggestion.llm.max-output-tokens" to 77,
      "suggestion.llm.ollama.model" to "tiny",
    )

    ApplicationContext.run(config).use { ctx ->
      val bound = ctx.getBean(LlmProperties::class.java)
      bound.maxOutputTokens shouldBe 77
      bound.ollama.model shouldBe "tiny"
    }
  }
}
