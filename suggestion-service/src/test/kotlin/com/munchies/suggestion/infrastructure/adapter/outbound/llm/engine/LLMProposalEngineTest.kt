package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.proposal.DraftItem
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.FailedProposal
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.UnreadableProposal
import com.munchies.suggestion.infrastructure.adapter.outbound.fixtures.proposalRequest
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.ProposalCodec
import dev.langchain4j.data.message.AiMessage
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.response.ChatResponse
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock

class LLMProposalEngineTest {
  private fun proposeWith(model: ChatModel): ProposalResult = LLMProposalEngine(
    codec = ProposalCodec(),
    model = model,
    descriptor = EngineDescriptor("provider", "model", ProposalCodec.PROMPT_VERSION),
    responseFormat = null,
    maxOutputTokens = 2048,
  ).propose(proposalRequest())

  private fun proposeFrom(answer: String): ProposalResult = proposeWith(
    mock {
      on { chat(any<ChatRequest>()) } doReturn
        ChatResponse.builder().aiMessage(AiMessage.from(answer)).build()
    },
  )

  @Test
  fun `returns what the model drafted, without checking the dishes`() {
    proposeFrom(
      """{"rationale": "why", "items": [{"item": "invented", "quantity": 99, "reason": "ok"}]}""",
    ) shouldBe Drafted(ProposalDraft("why", listOf(DraftItem("invented", 99, "ok"))))
  }

  @Test
  fun `an answer that cannot be read is unreadable`() {
    listOf(
      "",
      "Sure! Here are some dishes",
      """{"rationale": "why"}""",
      """{"rationale": "why", "items": [null]}""",
    ).forEach { withClue(it) { proposeFrom(it) shouldBe UnreadableProposal } }
  }

  @Test
  fun `a failed call is a failure`() {
    proposeWith(
      mock { on { chat(any<ChatRequest>()) } doThrow RuntimeException("too slow") },
    ) shouldBe FailedProposal
  }
}
