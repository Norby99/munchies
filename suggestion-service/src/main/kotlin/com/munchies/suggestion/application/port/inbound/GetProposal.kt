package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.domain.model.proposal.OrderProposal

/** Use case: a customer reads one of their proposals. */
interface GetProposal {
  /**
   * Null if there is no such proposal. One of another user is reported the same way, so that ids
   * cannot be probed.
   */
  fun execute(userId: String, proposalId: String): OrderProposal?
}
