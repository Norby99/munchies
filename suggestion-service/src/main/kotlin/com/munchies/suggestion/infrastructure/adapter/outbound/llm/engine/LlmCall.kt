package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.CodecSuccess
import com.munchies.suggestion.domain.port.Codec.CodecResult.Companion.MalformedCodecResult
import dev.langchain4j.data.message.UserMessage
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.ResponseFormat
import org.slf4j.Logger

/** How one [LlmCall] ended. */
sealed interface LlmAnswer<out Output> {
  data class Answered<out Output>(val result: Output) : LlmAnswer<Output>

  /** The model answered with no text. */
  data object NoAnswer : LlmAnswer<Nothing>

  /** The text is not the expected JSON, or the caller's check refused it. */
  data object Malformed : LlmAnswer<Nothing>

  /** The model could not be reached, refused the request or took too long. */
  data object Failed : LlmAnswer<Nothing>
}

/**
 * One question to [model], through the prompt and parser of [codec]: what every LLM engine of this
 * service has in common.
 *
 * [responseFormat] and [maxOutputTokens] travel with each request instead of being fixed on [model],
 * so the same model can serve requests that expect different answers. The format is null for
 * providers that cannot follow a schema, which then rely on the prompt alone; without a token limit,
 * the model's own applies. [logger] is the engine's, so that its log lines carry its name.
 */
class LlmCall<Input, Output : Any>(
  private val codec: Codec<Input, Output>,
  private val model: ChatModel,
  private val descriptor: EngineDescriptor,
  private val logger: Logger,
  private val responseFormat: ResponseFormat?,
  private val maxOutputTokens: Int? = null,
) {

  /**
   * Asks for [input]. A parsed answer goes through [check], which returns the part of it that can be
   * used, or null if none can.
   */
  fun ask(input: Input, check: (Output) -> Output? = { it }): LlmAnswer<Output> {
    val request = ChatRequest.builder()
      .messages(UserMessage.from(codec.encode(input)))
      .responseFormat(responseFormat)
      .maxOutputTokens(maxOutputTokens)
      .build()
    val text = try {
      model.chat(request).aiMessage().text()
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
      return LlmAnswer.Failed
    }
    return if (text.isNullOrEmpty()) LlmAnswer.NoAnswer else read(text, check)
  }

  private fun read(text: String, check: (Output) -> Output?): LlmAnswer<Output> =
    when (val decoded = codec.decode(text)) {
      is MalformedCodecResult -> LlmAnswer.Malformed
      // The check can throw on a null that the parser let through inside a list.
      is CodecSuccess -> runCatching { check(decoded.result) }.getOrNull()
        ?.let { LlmAnswer.Answered(it) }
        ?: LlmAnswer.Malformed
    }
}
