package com.munchies.suggestion.domain.port

/** Reads a JSON text as an [Output]. */
interface JsonParser<out Output : Any> {
  fun parse(raw: String): JsonParserResult<Output>

  sealed interface JsonParserResult<out Output> {
    companion object {
      data class JsonParserSuccess<out Output>(val result: Output) : JsonParserResult<Output>
      data object MalformedJsonParserResult : JsonParserResult<Nothing>
    }
  }
}
