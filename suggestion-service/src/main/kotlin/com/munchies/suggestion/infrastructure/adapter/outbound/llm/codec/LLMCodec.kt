package com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec

import com.fasterxml.jackson.databind.ObjectMapper
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.JsonParser
import com.munchies.suggestion.infrastructure.adapter.inbound.json.Lang4JSuggestionJsonParser

class LLMCodec(
  override val parser: JsonParser = Lang4JSuggestionJsonParser(),
) : Codec<SuggestionRequest> {

  override fun SuggestionRequest.render(): String {
    // Plain maps keep the menu as compact JSON, not the domain objects' toString().
    // A plain ObjectMapper is used on purpose: langchain4j's Json pretty-prints, and the resulting
    // unindented lines would also break trimIndent() on the template below.
    val menuJson = MENU_MAPPER.writeValueAsString(
      menu.map {
        mapOf(
          "id" to it.id.value,
          "name" to it.name,
          "description" to it.description,
          "price" to it.price,
        )
      },
    )
    val preferences = userPreferences.joinToString("; ") { it.preference }
    return """
      Prompt version: $PROMPT_VERSION

      You are a menu suggestion engine. Your only job is to select items from the provided menu.

      ### RULES
      - Respond with ONLY a JSON object. No explanation, no markdown, no code blocks.
      - Only use item IDs that appear in the menu below. Never invent IDs.
      - The "confidence" field must be exactly one of: HIGH, MEDIUM, LOW.
      - If no items are appropriate, return an empty suggestions array.

      ### OUTPUT FORMAT
      {
        "rationale": "<one sentence explaining the selection>",
        "confidence": "<HIGH|MEDIUM|LOW>",
        "suggestedMenuItems": [
          { "itemId": "<id of a menu item, copied verbatim as a string>", "reason": "<short reason>" }
        ]
      }

      ### MENU
      $menuJson

      ### USER CONTEXT
      Preferences: $preferences

      JSON:
    """.trimIndent()
  }

  companion object {
    private val MENU_MAPPER = ObjectMapper()

    /** Bump on every change to the prompt text: caching and feedback tagging key on it. */
    const val PROMPT_VERSION: String = "v1"
  }
}
