package com.munchies.suggestion.domain.model.proposal

/**
 * What the model answers, as it is: nothing in it can be trusted until [ProposalOffer.ordersFrom]
 * has checked it.
 */
data class ProposalDraft(val rationale: String, val items: List<DraftItem>)

/** [item] should be the key of an [OfferedDish]. */
data class DraftItem(val item: String, val quantity: Int, val reason: String)
