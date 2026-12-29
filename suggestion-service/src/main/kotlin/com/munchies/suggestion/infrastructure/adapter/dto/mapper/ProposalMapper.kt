package com.munchies.suggestion.infrastructure.adapter.dto.mapper

import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand
import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand.ConfirmedOrder
import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposedLineDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposedOrderDTO
import java.time.Instant
import java.time.temporal.ChronoUnit

object ProposalMapper {
  fun ProposeOrderDTO.toCommand(): ProposeOrderCommand = ProposeOrderCommand(
    userId = userId,
    request = request,
    restaurantIds = restaurantIds,
    cuisines = cuisines,
    lat = lat,
    lng = lng,
    radiusKm = radiusKm,
    budgetCents = budgetCents,
  )

  fun ConfirmProposalDTO.toCommand(proposalId: String): ConfirmProposalCommand =
    ConfirmProposalCommand(
      userId = userId,
      proposalId = proposalId,
      orders = orders.map { ConfirmedOrder(it.restaurantId, it.orderType, it.slotStartEpochMs) },
      customerName = customerName,
      customerPhone = customerPhone,
      deliveryAddress = deliveryAddress,
      bellName = bellName,
      lat = lat,
      lng = lng,
    )

  /** The proposal as it is at [now]: it may have expired, or an answer may never have come. */
  fun OrderProposal.toDTO(now: Instant): OrderProposalDTO = OrderProposalDTO(
    id = id.value,
    status = statusAt(now).name,
    rationale = rationale,
    orders = orders.map { it.toDTO(it.placement.at(now)) },
    totalCents = totalCents,
    budgetCents = budgetCents,
    overBudgetCents = overBudgetCents,
    // The database keeps milliseconds: a proposal must read the same before and after it is stored.
    expiresAt = expiresAt.truncatedTo(ChronoUnit.MILLIS).toString(),
  )

  private fun ProposedOrder.toDTO(placement: Placement) = ProposedOrderDTO(
    restaurantId = restaurantId.value,
    restaurantName = restaurantName,
    lines = lines.map { it.toDTO() },
    totalCents = totalCents,
    status = placement.name(),
    orderId = (placement as? Placement.Placed)?.orderId,
    placedTotalCents = (placement as? Placement.Placed)?.totalCents,
    failure = (placement as? Placement.Refused)?.reason,
  )

  private fun Placement.name() = when (this) {
    Placement.Proposed -> "PROPOSED"
    is Placement.Placing -> "PLACING"
    is Placement.Placed -> "PLACED"
    is Placement.Refused -> "REFUSED"
    Placement.Unknown -> "UNKNOWN"
  }

  private fun ProposedLine.toDTO() = ProposedLineDTO(
    itemId = itemId.value,
    name = name,
    quantity = quantity,
    unitPriceCents = unitPriceCents,
    reason = reason,
  )
}
