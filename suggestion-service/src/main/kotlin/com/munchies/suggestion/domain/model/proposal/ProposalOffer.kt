package com.munchies.suggestion.domain.model.proposal

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantChoice
import java.time.LocalDateTime

/** A dish the model can choose, which it knows by its [key] and never by its real id. */
data class OfferedDish(
  val key: String,
  val itemId: MenuItemId,
  val name: String,
  val description: String,
  val priceCents: Int,
)

data class OfferedRestaurant(val restaurant: Restaurant, val dishes: List<OfferedDish>)

/**
 * The dishes a proposal can be made of.
 *
 * Each has a short key, unique across the restaurants (`r1i3`). The model answers with keys, and
 * [ordersFrom] turns them back into dishes: so a dish cannot end up in another restaurant's order,
 * and the prompt is much shorter than with real ids.
 */
data class ProposalOffer(val restaurants: List<OfferedRestaurant>) {

  val isEmpty: Boolean get() = restaurants.isEmpty()

  /**
   * The orders [draft] asks for, at the prices of this offer; empty if nothing in it can be used.
   * Unknown keys and quantities out of range are dropped. A repeated dish is added up, and dropped
   * if the sum is out of range.
   */
  fun ordersFrom(draft: ProposalDraft): List<ProposedOrder> {
    val asked = draft.items.filter { it.quantity in ProposedLine.QUANTITIES }.groupBy { it.item }
    return restaurants.mapNotNull { (restaurant, dishes) ->
      val lines = dishes.mapNotNull { dish -> asked[dish.key]?.let { dish.lineFor(it) } }
      if (lines.isEmpty()) null else ProposedOrder(restaurant.id, restaurant.name, lines)
    }
  }

  private fun OfferedDish.lineFor(asked: List<DraftItem>): ProposedLine? {
    val quantity = asked.sumOf { it.quantity }
    if (quantity !in ProposedLine.QUANTITIES) return null
    return ProposedLine(itemId, name, quantity, priceCents, asked.first().reason)
  }

  companion object {
    /**
     * Offers the first [ProposedOrder.MAX_LINES] dishes of each menu that can be ordered at
     * [moment] (local time), and whose price can be used. A dish on several menus is offered once,
     * and a restaurant with nothing to offer is left out.
     */
    fun of(menus: Map<Restaurant, List<MenuItem>>, moment: LocalDateTime): ProposalOffer {
      require(menus.size <= RestaurantChoice.MAX_RESTAURANTS) { "Too many restaurants" }
      val offered = menus
        .mapValues { (_, items) -> items.filter { it.isAvailableAt(moment) }.toDishes() }
        .filterValues { it.isNotEmpty() }
        .entries.mapIndexed { index, (restaurant, dishes) ->
          val keyed = dishes.mapIndexed { i, dish -> dish.copy(key = "r${index + 1}i${i + 1}") }
          OfferedRestaurant(restaurant, keyed)
        }
      return ProposalOffer(offered)
    }

    /** The dishes that can be offered, still without a key. */
    private fun List<MenuItem>.toDishes(): List<OfferedDish> = mapNotNull { item ->
      item.priceCents?.takeIf { it <= ProposedLine.MAX_UNIT_PRICE_CENTS }
        ?.let { OfferedDish("", item.id, item.name, item.description, it) }
    }.distinctBy { it.itemId }.take(ProposedOrder.MAX_LINES)
  }
}
