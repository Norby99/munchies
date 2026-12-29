package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document

import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.data.annotation.Version
import io.micronaut.serde.annotation.Serdeable

/**
 * MongoDB document of a [com.munchies.suggestion.domain.model.proposal.OrderProposal], in the
 * `order_proposals` collection. Totals are not stored: they follow from the lines.
 *
 * @property request The customer's own words.
 * @property createdAt Creation time, in milliseconds since epoch, as [expiresAt].
 * @property status Name of a [com.munchies.suggestion.domain.model.proposal.ProposalStatus], either
 * `PROPOSED` or `DISCARDED`: the others are computed.
 * @property version Goes up by one with every update, which only applies to the version it was read at.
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
  @field:Version
  val version: Long,
)

/** @property placement Null only in documents older than this field, which count as malformed. */
@Serdeable
data class ProposedOrderDocument(
  val restaurantId: String,
  val restaurantName: String,
  val lines: List<ProposedLineDocument>,
  val placement: PlacementDocument?,
)

/**
 * What became of an order.
 *
 * @property type One of the constants below, which also decides which other fields are set.
 * @property since When it was sent, in milliseconds since epoch.
 */
@Serdeable
data class PlacementDocument(
  val type: String,
  val since: Long? = null,
  val orderId: String? = null,
  val totalCents: Int? = null,
  val reason: String? = null,
) {
  companion object {
    const val PROPOSED = "PROPOSED"
    const val PLACING = "PLACING"
    const val PLACED = "PLACED"
    const val REFUSED = "REFUSED"
    const val UNKNOWN = "UNKNOWN"
  }
}

@Serdeable
data class ProposedLineDocument(
  val itemId: String,
  val name: String,
  val quantity: Int,
  val unitPriceCents: Int,
  val reason: String,
)
