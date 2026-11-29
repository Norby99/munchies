package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.SuggestionConfidence
import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.chat.request.ResponseFormatType
import dev.langchain4j.model.chat.request.json.JsonArraySchema
import dev.langchain4j.model.chat.request.json.JsonObjectSchema
import dev.langchain4j.model.chat.request.json.JsonSchema

/**
 * JSON schema of [com.munchies.suggestion.domain.model.SuggestionResponse], sent to providers that
 * support structured output (Gemini). Ollama/Smol does not use it: it cannot reliably satisfy a strict
 * schema, so that path relies on the prompt and the tolerant parser instead.
 */
object SuggestionResponseSchema {
  val responseFormat: ResponseFormat =
    ResponseFormat.builder()
      .type(ResponseFormatType.JSON)
      .jsonSchema(
        JsonSchema.builder()
          .name("SuggestionResponse")
          .rootElement(
            JsonObjectSchema.builder()
              .addStringProperty("rationale", "One sentence explaining the selection")
              .addEnumProperty(
                "confidence",
                SuggestionConfidence.entries.map { it.name },
                "How confident the suggestion is",
              )
              .addProperty(
                "suggestedMenuItems",
                JsonArraySchema.builder()
                  .items(
                    JsonObjectSchema.builder()
                      .addStringProperty(
                        "itemId",
                        "Id of a menu item, copied verbatim from the menu",
                      )
                      .addStringProperty("reason", "Short reason for suggesting the item")
                      .required("itemId", "reason")
                      .build(),
                  )
                  .build(),
              )
              .required("rationale", "confidence", "suggestedMenuItems")
              .build(),
          )
          .build(),
      )
      .build()
}
