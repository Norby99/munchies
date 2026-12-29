package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.GetProposal
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.port.OrderProposalRepository

class GetProposalUseCase(
  private val repository: OrderProposalRepository,
) : GetProposal {

  override fun execute(userId: String, proposalId: String): OrderProposal? =
    repository.findById(ProposalId(proposalId))?.takeIf { it.userId == UserId(userId) }
}
