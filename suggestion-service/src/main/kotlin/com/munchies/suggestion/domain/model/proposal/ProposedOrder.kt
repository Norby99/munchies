package com.munchies.suggestion.domain.model.proposal

import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId

/** The part of a proposal that one restaurant would prepare. */
data class ProposedOrder(
  val restaurantId: RestaurantId,
  val restaurantName: String,
  val lines: List<ProposedLine>,
  val placement: Placement = Placement.Proposed,
) {
  init {
    require(lines.size in 1..MAX_LINES) { "An order needs between 1 and $MAX_LINES lines" }
    require(lines.distinctBy { it.itemId }.size == lines.size) { "An item can only be in one line" }
  }

  val totalCents: Int get() = lines.sumOf { it.totalCents }

  companion object {
    const val MAX_LINES = 60
  }
}

/**
 * One dish and how many of it. The name and the price are those of the menu when the proposal was
 * made; [reason] is the model's text.
 */
data class ProposedLine(
  val itemId: MenuItemId,
  val name: String,
  val quantity: Int,
  val unitPriceCents: Int,
  val reason: String,
) {
  init {
    require(quantity in QUANTITIES) { "The quantity must be in $QUANTITIES" }
    require(unitPriceCents in 0..MAX_UNIT_PRICE_CENTS) {
      "The price must be between 0 and $MAX_UNIT_PRICE_CENTS cents"
    }
  }

  val totalCents: Int get() = quantity * unitPriceCents

  companion object {
    val QUANTITIES = 1..50

    /**
     * 1000.00. Together with the other limits, it keeps the total of any proposal within an Int
     * (at most 1.5 billion cents).
     */
    const val MAX_UNIT_PRICE_CENTS = 100_000
  }
}
