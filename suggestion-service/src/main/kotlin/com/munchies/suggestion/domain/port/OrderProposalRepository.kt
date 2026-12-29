package com.munchies.suggestion.domain.port

import com.munchies.commons.Repository
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalId

/** Outbound port storing the proposals, which customers read and decide on later. */
interface OrderProposalRepository : Repository<ProposalId, OrderProposal> {
  /**
   * Stores a changed proposal, unless someone else changed it after it was read: two requests at once
   * must not both act on the same state, or an order could be sent twice.
   *
   * @return the proposal as stored, to base the next change on, or null if it was not stored.
   */
  fun replace(proposal: OrderProposal): OrderProposal?
}
