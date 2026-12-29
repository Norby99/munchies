package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.domain.model.proposal.OrderProposal

/** Use case: a customer turns a proposal down. */
interface DiscardProposal {
  fun execute(userId: String, proposalId: String): Result

  sealed interface Result {
    /** The proposal is discarded, now or already before. */
    data class Discarded(val proposal: OrderProposal) : Result

    /** There is no such proposal, or it belongs to another user. */
    data object ProposalNotFound : Result

    /** The proposal has expired. */
    data object ProposalExpired : Result

    /** An order of the proposal was sent: it can only be cancelled on its own. */
    data object ProposalConfirmed : Result
  }
}
