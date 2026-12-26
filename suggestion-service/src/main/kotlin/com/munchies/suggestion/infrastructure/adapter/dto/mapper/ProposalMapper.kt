package com.munchies.suggestion.infrastructure.adapter.dto.mapper

import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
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

  /** The proposal as it is at [now], which decides whether it has expired. */
  fun OrderProposal.toDTO(now: Instant): OrderProposalDTO = OrderProposalDTO(
    id = id.value,
    status = statusAt(now).name,
    rationale = rationale,
    orders = orders.map { it.toDTO() },
    totalCents = totalCents,
    budgetCents = budgetCents,
    overBudgetCents = overBudgetCents,
    // The database keeps milliseconds: a proposal must read the same before and after it is stored.
    expiresAt = expiresAt.truncatedTo(ChronoUnit.MILLIS).toString(),
  )

  private fun ProposedOrder.toDTO() = ProposedOrderDTO(
    restaurantId = restaurantId.value,
    restaurantName = restaurantName,
    lines = lines.map { it.toDTO() },
    totalCents = totalCents,
  )

  private fun ProposedLine.toDTO() = ProposedLineDTO(
    itemId = itemId.value,
    name = name,
    quantity = quantity,
    unitPriceCents = unitPriceCents,
    reason = reason,
  )
}
