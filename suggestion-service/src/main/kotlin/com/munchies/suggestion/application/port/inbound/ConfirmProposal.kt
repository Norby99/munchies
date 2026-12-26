package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand
import com.munchies.suggestion.domain.model.proposal.OrderProposal

/** Use case: a customer accepts a proposal, or a part of it, and the orders are really placed. */
interface ConfirmProposal {
  fun execute(command: ConfirmProposalCommand): Result

  sealed interface Result {
    /**
     * The orders were sent. What became of each one is in [proposal]: some, or even all of them, may
     * have been refused.
     */
    data class Sent(val proposal: OrderProposal) : Result

    /** The details are incomplete, or a restaurant is repeated or not in the proposal. */
    data class InvalidRequest(val reason: String) : Result

    /** There is no such proposal, or it belongs to another user. */
    data object ProposalNotFound : Result

    data object ProposalExpired : Result

    data object ProposalDiscarded : Result

    /** One of the orders exists, may exist, or is being sent: none was sent now. */
    data object AlreadySent : Result

    /** The confirmation could not be stored, so no order was sent. */
    data object NotSaved : Result
  }
}
