package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.proposal.OrderProposal

/**
 * Use case: a customer says what they want and gets a proposal of orders, possibly to several
 * restaurants. Nothing is ordered.
 */
interface ProposeOrder {
  fun execute(command: ProposeOrderCommand): Result

  sealed interface Result {
    /** [proposal] is stored, so it can be read again and decided on. */
    data class Proposed(val proposal: OrderProposal) : Result

    data class InvalidRequest(val reason: String) : Result

    /** No restaurant was found, or none has a dish that can be ordered now. */
    data object NothingAvailable : Result

    /** The restaurants or their menus could not be fetched. May be transient. */
    data object RestaurantsUnavailable : Result

    /** The engine found nothing that fits the request. */
    data object NothingSuitable : Result

    /** The engine kept answering something that cannot be used. */
    data object UnusableAnswer : Result

    /** The engine could not be reached or took too long. */
    data object EngineFailed : Result

    /** The proposal was made but could not be stored, so it could never be confirmed. */
    data object NotSaved : Result
  }
}
