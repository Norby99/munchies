package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.DiscardProposal
import com.munchies.suggestion.application.port.inbound.DiscardProposal.Result
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal.DiscardResult
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.port.OrderProposalRepository
import java.time.Clock

/** The rules (owner only, not once expired or confirmed) are the proposal's own. */
class DiscardProposalUseCase(
  private val repository: OrderProposalRepository,
  private val clock: Clock,
) : DiscardProposal {

  override fun execute(userId: String, proposalId: String): Result {
    val stored = repository.findById(ProposalId(proposalId)) ?: return Result.ProposalNotFound
    return when (val result = stored.discard(UserId(userId), clock.instant())) {
      is DiscardResult.Discarded -> {
        val saved = if (result.proposal == stored) stored else repository.replace(result.proposal)
        // Changed in the meantime: what the customer can do now depends on what it has become.
        saved?.let { Result.Discarded(it) } ?: execute(userId, proposalId)
      }
      DiscardResult.NotOwner -> Result.ProposalNotFound
      DiscardResult.Expired -> Result.ProposalExpired
      DiscardResult.AlreadyConfirmed -> Result.ProposalConfirmed
    }
  }
}
