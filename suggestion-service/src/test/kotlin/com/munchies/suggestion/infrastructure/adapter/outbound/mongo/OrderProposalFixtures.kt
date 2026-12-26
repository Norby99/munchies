package com.munchies.suggestion.infrastructure.adapter.outbound.mongo

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import java.time.Instant

/** Proposals shared by the Mongo adapter tests. */
object OrderProposalFixtures {
  val createdAt: Instant = Instant.parse("2026-12-26T12:00:00Z")

  /** Two restaurants, a budget, not decided yet. */
  val proposed = OrderProposal(
    id = ProposalId("proposal-1"),
    userId = UserId("user-1"),
    request = "pizza and sushi",
    rationale = "A bit of both",
    orders = listOf(
      ProposedOrder(
        RestaurantId("restaurant-1"),
        "Da Mario",
        listOf(
          ProposedLine(MenuItemId("item-1"), "Margherita", 2, 850, "classic"),
          ProposedLine(MenuItemId("item-2"), "Water", 1, 200, "to drink"),
        ),
      ),
      ProposedOrder(
        RestaurantId("restaurant-2"),
        "Kyoto",
        listOf(ProposedLine(MenuItemId("item-3"), "Nigiri", 1, 1200, "fresh")),
      ),
    ),
    budgetCents = 2500,
    engine = EngineDescriptor("gemini", "flash", "proposal-v1"),
    createdAt = createdAt,
  )

  val discardedWithoutBudget = proposed.copy(
    id = ProposalId("proposal-2"),
    budgetCents = null,
    status = ProposalStatus.DISCARDED,
  )
}
