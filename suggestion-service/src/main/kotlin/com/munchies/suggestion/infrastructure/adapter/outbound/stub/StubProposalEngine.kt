package com.munchies.suggestion.infrastructure.adapter.outbound.stub

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.proposal.DraftItem
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalRequest
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted

/**
 * Proposes one of the first dish of each of the first restaurants, without any model. For tests and
 * offline work, like [StubSuggestionEngine]: it ignores the customer's words and budget.
 */
class StubProposalEngine : ProposalEngine {
  override val descriptor = EngineDescriptor(
    provider = "stub",
    model = "none",
    promptVersion = "none",
  )

  override fun propose(request: ProposalRequest): ProposalResult = Drafted(
    ProposalDraft(
      rationale = "Stub proposal: the first dish of the first restaurants",
      items = request.offer.restaurants.take(MAX_RESTAURANTS).map {
        DraftItem(item = it.dishes.first().key, quantity = 1, reason = "Stub proposal")
      },
    ),
  )

  private companion object {
    const val MAX_RESTAURANTS = 2
  }
}
