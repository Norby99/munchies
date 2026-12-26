package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.proposal.DraftItem
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalRequest
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.FailedProposal
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.UnreadableProposal
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ResponseFormat
import org.slf4j.LoggerFactory

/**
 * Asks [model] for a proposal, through the prompt and parser of [codec] (see [LlmCall]).
 *
 * [responseFormat] is null for providers that cannot follow a schema. [maxOutputTokens] is separate
 * from the model's own limit: a proposal is longer than a suggestion, and one cut off is unreadable.
 */
class LLMProposalEngine(
  codec: Codec<ProposalRequest, ProposalDraft>,
  model: ChatModel,
  override val descriptor: EngineDescriptor,
  responseFormat: ResponseFormat?,
  maxOutputTokens: Int,
) : ProposalEngine {
  private val call = LlmCall(codec, model, descriptor, logger, responseFormat, maxOutputTokens)

  override fun propose(request: ProposalRequest): ProposalResult =
    when (val answer = call.ask(request) { draft -> draft.takeUnless { hasNull(it.items) } }) {
      is LlmAnswer.Answered -> Drafted(answer.result)
      LlmAnswer.NoAnswer, LlmAnswer.Malformed -> UnreadableProposal
      LlmAnswer.Failed -> FailedProposal
    }

  /** The parser lets a null through inside a list, whatever its type says. */
  private fun hasNull(items: List<DraftItem?>): Boolean = items.any { it == null }

  private companion object {
    val logger = LoggerFactory.getLogger(LLMProposalEngine::class.java)
  }
}
