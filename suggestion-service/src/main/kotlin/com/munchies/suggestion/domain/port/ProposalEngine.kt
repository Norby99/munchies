package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.model.proposal.ProposalOffer

/** Outbound port choosing, among the dishes of an offer, what fits a customer's words. */
interface ProposalEngine {
  /** The provider, model and prompt version this engine answers with; stored on every proposal. */
  val descriptor: EngineDescriptor

  fun propose(request: ProposalRequest): ProposalResult

  /**
   * @property text The customer's own words: never log them.
   * @property budgetCents The most the customer wants to spend, null if they did not say.
   */
  data class ProposalRequest(
    val offer: ProposalOffer,
    val text: String,
    val budgetCents: Int?,
  )

  sealed interface ProposalResult {
    companion object {
      /** The model answered. Its [draft] is not checked against the offer yet. */
      data class Drafted(val draft: ProposalDraft) : ProposalResult

      /** The model answered nothing, or something that cannot be read. */
      data object UnreadableProposal : ProposalResult

      /** The model could not be reached, refused the request or took too long. */
      data object FailedProposal : ProposalResult
    }
  }
}
