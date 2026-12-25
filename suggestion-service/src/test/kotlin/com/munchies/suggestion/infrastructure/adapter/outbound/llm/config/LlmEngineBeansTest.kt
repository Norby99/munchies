package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.CachingSuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMSuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.stub.StubSuggestionEngine
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.ollama.OllamaChatModel
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.micronaut.context.ApplicationContext
import java.time.Duration
import org.junit.jupiter.api.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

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

  private fun engine(
    llmProps: LlmProperties = props(),
    cacheProps: SuggestionCacheProperties = SuggestionCacheProperties(),
  ) = beans.getLlmEngine(mock<ChatModel>(), LLMCodec(), llmProps, cacheProps, SimpleMeterRegistry())

  @Test
  fun `Engine is wrapped in the response cache by default`() {
    engine().shouldBeInstanceOf<CachingSuggestionEngine>()
  }

  @Test
  fun `Bare engine is used when the response cache is disabled`() {
    val cacheProps = SuggestionCacheProperties().apply { response.enabled = false }

    engine(cacheProps = cacheProps).shouldBeInstanceOf<LLMSuggestionEngine>()
  }

  @Test
  fun `Response cache namespace names the active provider, its model and the prompt version`() {
    val onOllama = engine(props { ollama.model = "tiny" })
    val onGemini = engine(
      props {
        provider = LlmProperties.PROVIDER_GEMINI
        gemini.model = "flash"
      },
    )

    onOllama.shouldBeInstanceOf<CachingSuggestionEngine>().namespace shouldBe
      "ollama|tiny|${LLMCodec.PROMPT_VERSION}"
    onGemini.shouldBeInstanceOf<CachingSuggestionEngine>().namespace shouldBe
      "gemini|flash|${LLMCodec.PROMPT_VERSION}"
  }

  @Test
  fun `Response cache properties are bound from the suggestion cache block`() {
    val config = mapOf(
      "suggestion.llm.provider" to "ollama",
      "suggestion.cache.response.enabled" to false,
      "suggestion.cache.response.ttl" to "2m",
      "suggestion.cache.response.max-size" to 9,
    )

    ApplicationContext.run(config).use { ctx ->
      val response = ctx.getBean(SuggestionCacheProperties::class.java).response
      response.enabled shouldBe false
      response.ttl shouldBe Duration.ofMinutes(2)
      response.maxSize shouldBe 9L
    }
  }

  @Test
  fun `Application context wires the cached engine`() {
    ApplicationContext.run(mapOf("suggestion.llm.provider" to "ollama")).use { ctx ->
      ctx.getBean(SuggestionEngine::class.java).shouldBeInstanceOf<CachingSuggestionEngine>()
    }
  }

  @Test
  fun `Stub provider selects the stub engine and creates no model`() {
    ApplicationContext.run(mapOf("suggestion.llm.provider" to "stub")).use { ctx ->
      ctx.getBean(SuggestionEngine::class.java).shouldBeInstanceOf<StubSuggestionEngine>()
      ctx.containsBean(ChatModel::class.java) shouldBe false
    }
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

  @Test
  fun `Engine descriptor names the active provider, its model and the prompt version`() {
    val cached = engine(
      props {
        provider = LlmProperties.PROVIDER_GEMINI
        gemini.model = "flash"
      },
    )
    val bare = engine(
      props { ollama.model = "tiny" },
      SuggestionCacheProperties().apply { response.enabled = false },
    )

    cached.descriptor shouldBe EngineDescriptor("gemini", "flash", LLMCodec.PROMPT_VERSION)
    bare.descriptor shouldBe EngineDescriptor("ollama", "tiny", LLMCodec.PROMPT_VERSION)
  }

  /** The response format the engine wired for [provider] sends to the model. */
  private fun responseFormatSentTo(provider: String): ResponseFormat? {
    val model = mock<ChatModel>()
    val request = SuggestionRequest(
      user = UserId("user-id"),
      restaurantId = RestaurantId("restaurant-id"),
      menu = emptyList(),
      userPreferences = emptyList(),
    )
    beans.getLlmEngine(
      model,
      LLMCodec(),
      props { this.provider = provider },
      SuggestionCacheProperties(),
      SimpleMeterRegistry(),
    ).suggest(request)

    val captor = argumentCaptor<ChatRequest>()
    verify(model).chat(captor.capture())
    return captor.firstValue.responseFormat()
  }

  @Test
  fun `Gemini requests carry the suggestion schema`() {
    responseFormatSentTo(LlmProperties.PROVIDER_GEMINI) shouldBe
      SuggestionResponseSchema.responseFormat
  }

  @Test
  fun `Ollama requests carry no schema`() {
    responseFormatSentTo(LlmProperties.PROVIDER_OLLAMA) shouldBe null
  }
}
