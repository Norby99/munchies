package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.fixtures.proposalRequest
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.ProposalCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMProposalEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.stub.StubProposalEngine
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.json.JsonArraySchema
import dev.langchain4j.model.chat.request.json.JsonObjectSchema
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micronaut.context.ApplicationContext
import org.junit.jupiter.api.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class ProposalEngineBeansTest {
  private fun requestSentTo(provider: String): ChatRequest {
    val model = mock<ChatModel>()
    val props = LlmProperties().apply {
      this.provider = provider
      proposalMaxOutputTokens = 1234
    }
    ProposalEngineBeans().llmProposalEngine(model, props).propose(proposalRequest())

    val captor = argumentCaptor<ChatRequest>()
    verify(model).chat(captor.capture())
    return captor.firstValue
  }

  @Test
  fun `only Gemini gets the schema, and both get the token limit of proposals`() {
    val toGemini = requestSentTo(LlmProperties.PROVIDER_GEMINI)
    val toOllama = requestSentTo(LlmProperties.PROVIDER_OLLAMA)

    toGemini.responseFormat() shouldBe ProposalResponseSchema.responseFormat
    toOllama.responseFormat() shouldBe null
    listOf(toGemini, toOllama).map { it.maxOutputTokens() } shouldBe listOf(1234, 1234)
  }

  @Test
  fun `the schema describes a draft`() {
    val root = ProposalResponseSchema.responseFormat.jsonSchema().rootElement()
      .shouldBeInstanceOf<JsonObjectSchema>()
    val item = root.properties()["items"].shouldBeInstanceOf<JsonArraySchema>()
      .items().shouldBeInstanceOf<JsonObjectSchema>()

    root.required() shouldContainExactlyInAnyOrder listOf("rationale", "items")
    item.required() shouldContainExactlyInAnyOrder listOf("item", "quantity", "reason")
  }

  @Test
  fun `the provider selects the engine`() {
    ApplicationContext.run(mapOf("suggestion.llm.provider" to "stub")).use { ctx ->
      ctx.getBean(ProposalEngine::class.java).shouldBeInstanceOf<StubProposalEngine>()
    }
    val config =
      mapOf("suggestion.llm.provider" to "ollama", "suggestion.llm.ollama.model" to "tiny")
    ApplicationContext.run(config).use { ctx ->
      ctx.getBean(ProposalEngine::class.java).shouldBeInstanceOf<LLMProposalEngine>()
        .descriptor shouldBe EngineDescriptor("ollama", "tiny", ProposalCodec.PROMPT_VERSION)
    }
  }

  @Test
  fun `the token limit is bound, and 2048 by default`() {
    LlmProperties().proposalMaxOutputTokens shouldBe 2048
    ApplicationContext.run(mapOf("suggestion.llm.proposal-max-output-tokens" to 77)).use { ctx ->
      ctx.getBean(LlmProperties::class.java).proposalMaxOutputTokens shouldBe 77
    }
  }
}
