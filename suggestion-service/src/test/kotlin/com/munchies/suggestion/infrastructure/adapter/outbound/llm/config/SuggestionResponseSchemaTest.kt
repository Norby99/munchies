package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.SuggestionConfidence
import dev.langchain4j.model.chat.request.ResponseFormatType
import dev.langchain4j.model.chat.request.json.JsonArraySchema
import dev.langchain4j.model.chat.request.json.JsonEnumSchema
import dev.langchain4j.model.chat.request.json.JsonObjectSchema
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class SuggestionResponseSchemaTest {
  private val root = SuggestionResponseSchema.responseFormat.jsonSchema().rootElement()
    .shouldBeInstanceOf<JsonObjectSchema>()

  @Test
  fun `Schema requests JSON output`() {
    SuggestionResponseSchema.responseFormat.type() shouldBe ResponseFormatType.JSON
  }

  @Test
  fun `Schema describes the three response fields`() {
    root.properties().keys shouldContainExactlyInAnyOrder listOf(
      "rationale",
      "confidence",
      "suggestedMenuItems",
    )
    root.required() shouldContainExactlyInAnyOrder listOf(
      "rationale",
      "confidence",
      "suggestedMenuItems",
    )
  }

  @Test
  fun `Confidence enum matches the domain`() {
    val confidence = root.properties()["confidence"].shouldBeInstanceOf<JsonEnumSchema>()

    confidence.enumValues() shouldContainExactlyInAnyOrder SuggestionConfidence.entries.map {
      it.name
    }
  }

  @Test
  fun `Suggested item ids are strings`() {
    val items = root.properties()["suggestedMenuItems"].shouldBeInstanceOf<JsonArraySchema>()
      .items().shouldBeInstanceOf<JsonObjectSchema>()

    items.properties().keys shouldContainExactlyInAnyOrder listOf("itemId", "reason")
  }
}
