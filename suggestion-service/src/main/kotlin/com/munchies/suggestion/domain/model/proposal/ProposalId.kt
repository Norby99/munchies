package com.munchies.suggestion.domain.model.proposal

import com.munchies.commons.UUIDEntityId

data class ProposalId(override val value: String = newId()) : UUIDEntityId(value)
