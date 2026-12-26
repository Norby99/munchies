package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.chat.request.ResponseFormatType
import dev.langchain4j.model.chat.request.json.JsonArraySchema
import dev.langchain4j.model.chat.request.json.JsonObjectSchema
import dev.langchain4j.model.chat.request.json.JsonSchema

/**
 * JSON schema of [com.munchies.suggestion.domain.model.proposal.ProposalDraft]. Sent to Gemini only,
 * for the reason given in [SuggestionResponseSchema].
 */
object ProposalResponseSchema {
  private val item = JsonObjectSchema.builder()
    .addStringProperty("item", "Key of a dish, copied verbatim from the menus")
    .addIntegerProperty("quantity", "How many, from 1 to 50")
    .addStringProperty("reason", "Short reason for choosing the dish")
    .required("item", "quantity", "reason")
    .build()

  val responseFormat: ResponseFormat =
    ResponseFormat.builder()
      .type(ResponseFormatType.JSON)
      .jsonSchema(
        JsonSchema.builder()
          .name("ProposalDraft")
          .rootElement(
            JsonObjectSchema.builder()
              .addStringProperty("rationale", "One sentence explaining the whole choice")
              .addProperty("items", JsonArraySchema.builder().items(item).build())
              .required("rationale", "items")
              .build(),
          )
          .build(),
      )
      .build()
}
