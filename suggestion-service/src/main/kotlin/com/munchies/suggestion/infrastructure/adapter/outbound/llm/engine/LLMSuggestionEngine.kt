package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.CodecSuccess
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.MalformedCodecResult
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import dev.langchain4j.data.message.UserMessage
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.ResponseFormat
import org.slf4j.LoggerFactory

/**
 * Asks [model] for a suggestion, through the prompt and parser of [codec].
 *
 * [responseFormat] travels with each request instead of being fixed on [model], so the same model
 * can also serve requests that expect another kind of answer. It is null for providers that cannot
 * follow a schema, which then rely on the prompt alone.
 */
class LLMSuggestionEngine(
  private val codec: Codec<SuggestionRequest>,
  private val model: ChatModel,
  override val descriptor: EngineDescriptor,
  private val responseFormat: ResponseFormat?,
) : SuggestionEngine {

  override fun suggest(request: SuggestionRequest): SuggestionEngine.SuggestionResult {
    val chatRequest = ChatRequest.builder()
      .messages(UserMessage.from(codec.encode(request)))
      .responseFormat(responseFormat)
      .build()
    return try {
      val rawResponse = model.chat(chatRequest).aiMessage().text()
      if (rawResponse.isNullOrEmpty()) return EmptySuggestion
      when (val decodedResponse = codec.decode(rawResponse)) {
        is MalformedCodecResult -> MalformedSuggestion
        is CodecSuccess -> onMenuOnly(decodedResponse.result, request)
      }
    } catch (
      @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
      // Type only (e.g. RateLimitException): the message can quote the request, i.e. user text.
      logger.warn(
        "Call to {} model {} failed: {}",
        descriptor.provider,
        descriptor.model,
        e.javaClass.simpleName,
      )
      TimeoutSuggestion
    }
  }

  /**
   * Discards the invented items. An answer made of invented items only is malformed, so that it is
   * retried and never cached; an answer that suggests nothing to begin with is left as it is.
   */
  private fun onMenuOnly(
    response: SuggestionResponse,
    request: SuggestionRequest,
  ): SuggestionEngine.SuggestionResult {
    val restricted = response.restrictedTo(request.menu)
    val onlyInvented =
      restricted.suggestedMenuItems.isEmpty() && response.suggestedMenuItems.isNotEmpty()
    return if (onlyInvented) MalformedSuggestion else SuggestionSuccess(restricted)
  }

  private companion object {
    val logger = LoggerFactory.getLogger(LLMSuggestionEngine::class.java)
  }
}
