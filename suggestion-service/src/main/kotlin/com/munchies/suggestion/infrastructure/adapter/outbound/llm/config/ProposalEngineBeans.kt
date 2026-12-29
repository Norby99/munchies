package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.ProposalCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.LLMProposalEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.stub.StubProposalEngine
import dev.langchain4j.model.chat.ChatModel
import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton

/**
 * Wires the [ProposalEngine] on the same [ChatModel] as the suggestions (see [LlmEngineBeans]).
 * There is no response cache: customers rarely write the same request twice.
 */
@Factory
class ProposalEngineBeans {

  @Singleton
  @Requires(property = "suggestion.llm.provider", value = LlmProperties.PROVIDER_STUB)
  fun stubProposalEngine(): ProposalEngine = StubProposalEngine()

  @Singleton
  @Requires(property = "suggestion.llm.provider", notEquals = LlmProperties.PROVIDER_STUB)
  fun llmProposalEngine(model: ChatModel, props: LlmProperties): ProposalEngine = LLMProposalEngine(
    codec = ProposalCodec(),
    model = model,
    descriptor = props.descriptorFor(ProposalCodec.PROMPT_VERSION),
    responseFormat = ProposalResponseSchema.responseFormat
      .takeIf { props.provider == LlmProperties.PROVIDER_GEMINI },
    maxOutputTokens = props.proposalMaxOutputTokens,
  )
}
