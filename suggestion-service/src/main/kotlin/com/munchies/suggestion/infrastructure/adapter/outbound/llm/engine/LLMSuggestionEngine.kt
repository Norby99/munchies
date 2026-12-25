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
import dev.langchain4j.model.chat.ChatModel

class LLMSuggestionEngine(
  private val codec: Codec<SuggestionRequest>,
  private val model: ChatModel,
  override val descriptor: EngineDescriptor,
) : SuggestionEngine {

  override fun suggest(request: SuggestionRequest): SuggestionEngine.SuggestionResult {
    val encodedRequest = codec.encode(request)
    return try {
      val rawResponse = model.chat(encodedRequest)
      if (rawResponse.isNullOrEmpty()) return EmptySuggestion
      when (val decodedResponse = codec.decode(rawResponse)) {
        is MalformedCodecResult -> MalformedSuggestion
        is CodecSuccess -> onMenuOnly(decodedResponse.result, request)
      }
    } catch (_: Exception) {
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
}
