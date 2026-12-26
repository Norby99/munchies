package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.port.JsonParser.JsonParserResult.Companion.JsonParserSuccess

/** Turns an [Input] into the text a model is asked, and the model's raw text into an [Output]. */
interface Codec<Input, out Output : Any> {
  val parser: JsonParser<Output>

  fun decode(raw: String): CodecResult<Output> = when (val res = parser.parse(raw)) {
    is JsonParserSuccess -> CodecResult.Companion.CodecSuccess(res.result)
    else -> CodecResult.Companion.MalformedCodecResult
  }

  fun encode(request: Input): String = request.render()

  fun Input.render(): String

  sealed interface CodecResult<out Output> {
    companion object {
      data class CodecSuccess<out Output>(val result: Output) : CodecResult<Output>
      data object MalformedCodecResult : CodecResult<Nothing>
    }
  }
}
