package com.munchies.suggestion.domain.port

import com.munchies.commons.Repository
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalId

/** Outbound port storing the proposals, which customers read and decide on later. */
interface OrderProposalRepository : Repository<ProposalId, OrderProposal>
