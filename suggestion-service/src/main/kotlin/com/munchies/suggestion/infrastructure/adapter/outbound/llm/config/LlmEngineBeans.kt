package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CaffeineCaches
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.SuggestionCacheProperties
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.CachingSuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMSuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.SuggestionCacheKey
import com.munchies.suggestion.infrastructure.adapter.outbound.stub.StubSuggestionEngine
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.ollama.OllamaChatModel
import io.micrometer.core.instrument.MeterRegistry
import io.micronaut.context.annotation.Context
import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton
import java.time.Duration
import org.slf4j.LoggerFactory

/**
 * Wires the [SuggestionEngine] on top of the [ChatModel] selected by `suggestion.llm.provider`.
 * The engine itself stays provider-agnostic. The `stub` provider has no model: it replaces the engine.
 */
@Factory
class LlmEngineBeans {

  @Singleton
  @Requires(property = "suggestion.llm.provider", value = LlmProperties.PROVIDER_GEMINI)
  fun geminiChatModel(props: LlmProperties): ChatModel {
    // The key is never part of the message: it must not reach logs.
    check(props.gemini.apiKey.isNotBlank()) {
      "suggestion.llm.provider is 'gemini' but GEMINI_API_KEY is not set"
    }
    return GoogleAiGeminiChatModel.builder()
      .apiKey(props.gemini.apiKey)
      .modelName(props.gemini.model)
      .temperature(props.temperature)
      .maxOutputTokens(props.maxOutputTokens)
      .timeout(Duration.ofSeconds(props.timeoutSeconds))
      .maxRetries(NO_RETRIES)
      .build()
  }

  // application.yml defaults the provider to ollama, so the service starts without an API key.
  @Singleton
  @Requires(property = "suggestion.llm.provider", value = LlmProperties.PROVIDER_OLLAMA)
  fun ollamaChatModel(props: LlmProperties): ChatModel = OllamaChatModel.builder()
    .baseUrl(props.ollama.url)
    .modelName(props.ollama.model)
    .temperature(props.temperature)
    .numPredict(props.maxOutputTokens)
    .timeout(Duration.ofSeconds(props.timeoutSeconds))
    .maxRetries(NO_RETRIES)
    .build()

  @Singleton
  fun suggestionCodec(): Codec<SuggestionRequest, SuggestionResponse> = LLMCodec()

  /** Created at startup, so that the warning is seen before the first suggestion. */
  @Context
  @Requires(property = "suggestion.llm.provider", value = LlmProperties.PROVIDER_STUB)
  fun stubEngine(): SuggestionEngine {
    logger.warn("suggestion.llm.provider is 'stub': suggestions are canned, no model is called")
    return StubSuggestionEngine()
  }

  /** The LLM engine, behind a response cache unless `suggestion.cache.response.enabled` is false. */
  @Singleton
  @Requires(property = "suggestion.llm.provider", notEquals = LlmProperties.PROVIDER_STUB)
  fun getLlmEngine(
    model: ChatModel,
    codec: Codec<SuggestionRequest, SuggestionResponse>,
    llmProperties: LlmProperties,
    cacheProperties: SuggestionCacheProperties,
    meterRegistry: MeterRegistry,
  ): SuggestionEngine {
    val descriptor = EngineDescriptor(
      provider = llmProperties.provider,
      model = activeModel(llmProperties),
      promptVersion = LLMCodec.PROMPT_VERSION,
    )
    val engine = LLMSuggestionEngine(codec, model, descriptor, responseFormat(llmProperties))
    val settings = cacheProperties.response
    if (!settings.enabled) return engine
    return CachingSuggestionEngine(
      delegate = engine,
      namespace = SuggestionCacheKey.namespace(
        provider = descriptor.provider,
        model = descriptor.model,
        promptVersion = descriptor.promptVersion,
      ),
      cache = CaffeineCaches.build(settings),
      counters = CacheCounters(meterRegistry, CachingSuggestionEngine.CACHE_NAME),
    )
  }

  /** The model name of the provider selected by `suggestion.llm.provider`. */
  private fun activeModel(props: LlmProperties): String = when (props.provider) {
    LlmProperties.PROVIDER_GEMINI -> props.gemini.model
    else -> props.ollama.model
  }

  /** The suggestion schema, or null for Ollama: see [SuggestionResponseSchema]. */
  private fun responseFormat(props: LlmProperties): ResponseFormat? = when (props.provider) {
    LlmProperties.PROVIDER_GEMINI -> SuggestionResponseSchema.responseFormat
    else -> null
  }

  private companion object {
    /**
     * One call per attempt: MultipleAttemptSuggestMenuItemUseCase already retries, and langchain4j's
     * own retries would multiply with it.
     */
    const val NO_RETRIES = 0

    val logger = LoggerFactory.getLogger(LlmEngineBeans::class.java)
  }
}
