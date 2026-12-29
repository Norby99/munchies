package com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec

import com.fasterxml.jackson.databind.ObjectMapper
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.JsonParser
import com.munchies.suggestion.infrastructure.adapter.inbound.json.Lang4JJsonParser

class LLMCodec(
  override val parser: JsonParser<SuggestionResponse> =
    Lang4JJsonParser(SuggestionResponse::class.java),
) : Codec<SuggestionRequest, SuggestionResponse> {

  /**
   * Renders the prompt from the most stable part to the most volatile one:
   * version and rules (same for every request), output format (same for every request), menu
   * (same for every request on one restaurant), then the user's own data: the items they liked here
   * before (only when there are any) and their preferences last.
   *
   * The order is deliberate. Gemini's implicit caching discounts a prompt prefix it has seen
   * recently, so everything before `### USER CONTEXT` must stay byte-identical across users of the
   * same restaurant. Do not move anything request-specific above the menu.
   * Note that implicit caching only applies above a minimum prompt size (about 1024-2048 tokens on
   * 2.5 Flash), which only large menus reach.
   *
   * Bump [PROMPT_VERSION] on every change to this text: it is part of the response cache key, so
   * answers cached for the old prompt are not served for the new one.
   */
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
    // Only rendered when there is something to say, so a user without history gets the same
    // layout as before. It is spliced in after trimIndent(): its unindented lines would otherwise
    // break the indentation trimming of the template.
    val likedSection = if (previouslyLiked.isEmpty()) {
      ""
    } else {
      listOf(
        "",
        "### PREVIOUSLY LIKED HERE",
        "The user liked these items when they were suggested before. Treat them as a signal of",
        "the user's taste, not as items to repeat: suggest them again only if they fit the",
        "preferences, and prefer similar items the user has not tried.",
      ).plus(previouslyLiked.map { "- ${it.id.value}: ${it.name}" })
        .plus("")
        .joinToString("\n")
    }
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
      $LIKED_PLACEHOLDER
      ### USER CONTEXT
      Preferences: $preferences

      JSON:
    """.trimIndent().replace(LIKED_PLACEHOLDER, likedSection)
  }

  companion object {
    private val MENU_MAPPER = ObjectMapper()

    /** Marks the line of the template that the previously liked section replaces. */
    private const val LIKED_PLACEHOLDER = "{{PREVIOUSLY_LIKED}}"

    /** Bump on every change to the prompt text: caching and feedback tagging key on it. */
    const val PROMPT_VERSION: String = "v2"
  }
}
