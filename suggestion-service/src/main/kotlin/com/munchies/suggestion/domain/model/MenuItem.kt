package com.munchies.suggestion.domain.model

import com.munchies.commons.AggregateRoot
import java.math.BigDecimal
import java.time.LocalDateTime

/** [availability] holds the rules of the item's menu; with no rules the item is always available. */
data class MenuItem(
  override val id: MenuItemId,
  val name: String,
  val description: String,
  val price: Double,
  val availability: List<Availability> = emptyList(),
) : AggregateRoot<MenuItemId>(id = id) {

  /** The [price] in cents, or null if it is negative, too large or not a whole number of cents. */
  val priceCents: Int?
    get() = runCatching { BigDecimal.valueOf(price).movePointRight(2).intValueExact() }
      .getOrNull()
      ?.takeIf { it >= 0 }

  /** Whether the item can be ordered at [moment], in the restaurant's local time. */
  fun isAvailableAt(moment: LocalDateTime): Boolean = availability.all { it.holdsAt(moment) }
}
