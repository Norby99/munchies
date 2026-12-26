package com.munchies.suggestion.application.port.inbound.command

import java.time.Instant

/**
 * Input of [com.munchies.suggestion.application.port.inbound.ProposeOrder]. It holds the customer's
 * words and position: never log it.
 *
 * @property request What the customer wants, in their own words.
 * @property restaurantIds Restaurants to order from. When given, there is nothing to search, so
 * neither cuisines nor a position can be.
 * @property cuisines Names of the cuisines to search for; any, if empty.
 * @property lat Position to search around, always with [lng]; [radiusKm] is optional.
 * @property budgetCents The most the customer wants to spend, null if they did not say.
 * @property requestedAt When the request arrived: the time limits count from here.
 */
data class ProposeOrderCommand(
  val userId: String,
  val request: String,
  val restaurantIds: List<String> = emptyList(),
  val cuisines: List<String> = emptyList(),
  val lat: Double? = null,
  val lng: Double? = null,
  val radiusKm: Double? = null,
  val budgetCents: Int? = null,
  val requestedAt: Instant = Instant.now(),
)
