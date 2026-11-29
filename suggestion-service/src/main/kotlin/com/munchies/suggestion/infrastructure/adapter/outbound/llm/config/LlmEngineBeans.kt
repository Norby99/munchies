package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMSuggestionEngine
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.ollama.OllamaChatModel
import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton
import java.time.Duration

/**
 * Wires the [SuggestionEngine] on top of the [ChatModel] selected by `suggestion.llm.provider`.
 * The engine itself stays provider-agnostic.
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
      .responseFormat(SuggestionResponseSchema.responseFormat)
      .build()
  }

  // application.yml defaults the provider to ollama, so local runs and CI need no API key.
  @Singleton
  @Requires(property = "suggestion.llm.provider", value = LlmProperties.PROVIDER_OLLAMA)
  fun ollamaChatModel(props: LlmProperties): ChatModel =
    OllamaChatModel.builder()
      .baseUrl(props.ollama.url)
      .modelName(props.ollama.model)
      .temperature(props.temperature)
      .numPredict(props.maxOutputTokens)
      .timeout(Duration.ofSeconds(props.timeoutSeconds))
      .build()

  @Singleton
  fun suggestionCodec(): Codec<SuggestionRequest> = LLMCodec()

  @Singleton
  fun getLlmEngine(
    model: ChatModel,
    codec: Codec<SuggestionRequest>,
  ): SuggestionEngine = LLMSuggestionEngine(codec, model)
}
