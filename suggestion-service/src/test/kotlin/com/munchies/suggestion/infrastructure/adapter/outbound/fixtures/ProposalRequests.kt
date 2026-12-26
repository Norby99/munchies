package com.munchies.suggestion.infrastructure.adapter.outbound.fixtures

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.proposal.ProposalOffer
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalRequest
import java.time.LocalDateTime

/** A request over [restaurants] restaurants with two dishes each, called `dish-1a`, `dish-1b`... */
fun proposalRequest(
  restaurants: Int = 2,
  text: String = "pizza for three",
  budgetCents: Int? = null,
  dishName: (String) -> String = { "Name of $it" },
): ProposalRequest {
  val menus = (1..restaurants).associate { number ->
    val restaurant =
      Restaurant(RestaurantId("restaurant-$number"), "Place $number", listOf("PIZZA"))
    restaurant to listOf("dish-${number}a", "dish-${number}b").map {
      MenuItem(MenuItemId(it), dishName(it), "Description", 8.5)
    }
  }
  return ProposalRequest(ProposalOffer.of(menus, LocalDateTime.MIN), text, budgetCents)
}
