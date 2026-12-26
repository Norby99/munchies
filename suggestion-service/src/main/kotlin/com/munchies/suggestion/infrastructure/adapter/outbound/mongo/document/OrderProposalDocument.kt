package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document

import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.serde.annotation.Serdeable

/**
 * MongoDB document of a [com.munchies.suggestion.domain.model.proposal.OrderProposal], in the
 * `order_proposals` collection. Totals are not stored: they follow from the lines.
 *
 * @property request The customer's own words.
 * @property createdAt Creation time, in milliseconds since epoch, as [expiresAt].
 * @property status Name of a [com.munchies.suggestion.domain.model.proposal.ProposalStatus], never
 * `EXPIRED`.
 */
@MappedEntity("order_proposals")
data class OrderProposalDocument(
  @field:Id
  val id: String,
  val userId: String,
  val request: String,
  val rationale: String,
  val orders: List<ProposedOrderDocument>,
  val budgetCents: Int?,
  val engine: EngineDocument,
  val createdAt: Long,
  val expiresAt: Long,
  val status: String,
)

@Serdeable
data class ProposedOrderDocument(
  val restaurantId: String,
  val restaurantName: String,
  val lines: List<ProposedLineDocument>,
)

@Serdeable
data class ProposedLineDocument(
  val itemId: String,
  val name: String,
  val quantity: Int,
  val unitPriceCents: Int,
  val reason: String,
)
