package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import kotlin.js.JsExport

/** Order proposals. A proposal is only visible to the customer it was made for. */
@JsExport
object ProposalAPI {
  interface ProposeOrderAPI<Response> {
    fun proposeOrder(request: ProposeOrderRequest): Response
  }

  interface GetProposalAPI<Response> {
    /**
     * @param id The proposal id.
     * @param userId The customer reading it; see
     * [com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig.USER_ID_QUERY].
     */
    fun getProposal(id: String, userId: String): Response
  }

  interface DiscardProposalAPI<Response> {
    /**
     * @param id The proposal id.
     * @param request The id of the customer discarding it.
     */
    fun discardProposal(id: String, request: DiscardProposalRequest): Response
  }

  interface ConfirmProposalAPI<Response> {
    /**
     * Places orders of the proposal. A success only means that they were sent: each order in the
     * answer tells what became of it.
     *
     * @param id The proposal id.
     * @param request The orders to place, and how to receive them.
     */
    fun confirmProposal(id: String, request: ConfirmProposalRequest): Response
  }
}
