package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.EngineDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.OrderProposalDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.PlacementDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.ProposedLineDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.ProposedOrderDocument
import java.time.Instant

/** Converts between the [OrderProposal] aggregate and its [OrderProposalDocument]. */
object OrderProposalDocumentFactory {

  fun OrderProposal.toDocument(): OrderProposalDocument = OrderProposalDocument(
    id = id.value,
    userId = userId.value,
    request = request,
    rationale = rationale,
    orders = orders.map { it.toDocument() },
    budgetCents = budgetCents,
    engine = EngineDocument(engine.provider, engine.model, engine.promptVersion),
    createdAt = createdAt.toEpochMilli(),
    expiresAt = expiresAt.toEpochMilli(),
    status = status.name,
    version = version,
  )

  /** The proposal, or `null` if the document is malformed (unknown status, no orders, and so on). */
  fun OrderProposalDocument.toNullableDomain(): OrderProposal? = runCatching {
    OrderProposal(
      id = ProposalId(id),
      userId = UserId(userId),
      request = request,
      rationale = rationale,
      orders = orders.map { it.toDomain() },
      budgetCents = budgetCents,
      engine = EngineDescriptor(engine.provider, engine.model, engine.promptVersion),
      createdAt = Instant.ofEpochMilli(createdAt),
      expiresAt = Instant.ofEpochMilli(expiresAt),
      status = ProposalStatus.valueOf(status),
      version = version,
    )
  }.getOrNull()

  private fun ProposedOrder.toDocument() = ProposedOrderDocument(
    restaurantId = restaurantId.value,
    restaurantName = restaurantName,
    lines = lines.map {
      ProposedLineDocument(it.itemId.value, it.name, it.quantity, it.unitPriceCents, it.reason)
    },
    placement = placement.toDocument(),
  )

  private fun ProposedOrderDocument.toDomain() = ProposedOrder(
    restaurantId = RestaurantId(restaurantId),
    restaurantName = restaurantName,
    lines = lines.map {
      ProposedLine(MenuItemId(it.itemId), it.name, it.quantity, it.unitPriceCents, it.reason)
    },
    placement = requireNotNull(placement).toDomain(),
  )

  private fun Placement.toDocument(): PlacementDocument = when (this) {
    Placement.Proposed -> PlacementDocument(PlacementDocument.PROPOSED)
    is Placement.Placing ->
      PlacementDocument(PlacementDocument.PLACING, since = since.toEpochMilli())
    is Placement.Placed ->
      PlacementDocument(PlacementDocument.PLACED, orderId = orderId, totalCents = totalCents)
    is Placement.Refused -> PlacementDocument(PlacementDocument.REFUSED, reason = reason)
    Placement.Unknown -> PlacementDocument(PlacementDocument.UNKNOWN)
  }

  /** Fails on an unknown type or a missing field, which makes the whole proposal malformed. */
  private fun PlacementDocument.toDomain(): Placement = when (type) {
    PlacementDocument.PROPOSED -> Placement.Proposed
    PlacementDocument.PLACING -> Placement.Placing(Instant.ofEpochMilli(requireNotNull(since)))
    PlacementDocument.PLACED ->
      Placement.Placed(requireNotNull(orderId), requireNotNull(totalCents))
    PlacementDocument.REFUSED -> Placement.Refused(requireNotNull(reason))
    PlacementDocument.UNKNOWN -> Placement.Unknown
    else -> throw IllegalArgumentException("Unknown placement: $type")
  }
}
