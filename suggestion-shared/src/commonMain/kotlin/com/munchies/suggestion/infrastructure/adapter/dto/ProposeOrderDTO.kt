package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a customer wants to order, in their own words. Everything but [request] is optional.
 *
 * @property userId Set by gateway-service from the JWT, whatever the client sends.
 * @property request At most 500 characters.
 * @property restaurantIds Restaurants to order from, at most 5. They replace the search, so they
 * cannot be sent together with [cuisines] or a position.
 * @property cuisines Names of the cuisines to search for (see `Cuisine` in restaurant-service).
 * @property lat Position to search around, always together with [lng].
 * @property radiusKm How far from the position to search; needs [lat] and [lng].
 * @property budgetCents The most the customer wants to spend. A proposal can still exceed it.
 */
@JsExport
@Serializable
@SerialName("ProposeOrderDTO")
data class ProposeOrderDTO(
  val userId: String = "",
  val request: String,
  val restaurantIds: List<String> = emptyList(),
  val cuisines: List<String> = emptyList(),
  val lat: Double? = null,
  val lng: Double? = null,
  val radiusKm: Double? = null,
  val budgetCents: Int? = null,
)
