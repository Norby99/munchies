package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ResponseFormat
import org.slf4j.LoggerFactory

/**
 * Asks [model] for a suggestion, through the prompt and parser of [codec] (see [LlmCall]).
 *
 * [responseFormat] is null for providers that cannot follow a schema.
 */
class LLMSuggestionEngine(
  codec: Codec<SuggestionRequest, SuggestionResponse>,
  model: ChatModel,
  override val descriptor: EngineDescriptor,
  responseFormat: ResponseFormat?,
) : SuggestionEngine {
  private val call = LlmCall(codec, model, descriptor, logger, responseFormat)

  override fun suggest(request: SuggestionRequest): SuggestionEngine.SuggestionResult =
    when (val answer = call.ask(request) { onMenuOnly(it, request) }) {
      is LlmAnswer.Answered -> SuggestionSuccess(answer.result)
      LlmAnswer.NoAnswer -> EmptySuggestion
      LlmAnswer.Malformed -> MalformedSuggestion
      LlmAnswer.Failed -> TimeoutSuggestion
    }

  /**
   * Discards the invented items. An answer made of invented items only is refused (null), so that it
   * is retried and never cached; an answer that suggests nothing to begin with is left as it is.
   */
  private fun onMenuOnly(
    response: SuggestionResponse,
    request: SuggestionRequest,
  ): SuggestionResponse? {
    val restricted = response.restrictedTo(request.menu)
    val onlyInvented =
      restricted.suggestedMenuItems.isEmpty() && response.suggestedMenuItems.isNotEmpty()
    return restricted.takeUnless { onlyInvented }
  }

  private companion object {
    val logger = LoggerFactory.getLogger(LLMSuggestionEngine::class.java)
  }
}
