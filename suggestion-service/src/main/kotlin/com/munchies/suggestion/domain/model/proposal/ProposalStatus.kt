package com.munchies.suggestion.domain.model.proposal

enum class ProposalStatus {
  /** Waiting for the customer to decide. */
  PROPOSED,

  /** The customer does not want it. */
  DISCARDED,

  /** Nobody decided in time. Follows from the clock, so it is never stored. */
  EXPIRED,
}
