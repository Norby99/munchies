package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Orders proposed to a customer. Nothing is ordered until the customer confirms them.
 *
 * @property status `PROPOSED`, `CONFIRMED` (at least one order was sent and not refused), `DISCARDED`
 * or `EXPIRED`.
 * @property rationale One sentence explaining the choice, written by a model.
 * @property orders One per restaurant.
 * @property budgetCents The budget the customer gave, if any.
 * @property overBudgetCents How much the total exceeds the budget; 0 if it does not.
 * @property expiresAt When the proposal stops being valid, as an ISO-8601 instant.
 */
@JsExport
@Serializable
@SerialName("OrderProposalDTO")
data class OrderProposalDTO(
  val id: String,
  val status: String,
  val rationale: String,
  val orders: List<ProposedOrderDTO>,
  val totalCents: Int,
  val budgetCents: Int? = null,
  val overBudgetCents: Int,
  val expiresAt: String,
)

/**
 * The part of a proposal that one restaurant would prepare.
 *
 * @property totalCents The total as proposed.
 * @property status `PROPOSED` (not sent), `PLACING`, `PLACED`, `REFUSED` (it does not exist, and can
 * be confirmed again) or `UNKNOWN` (it may exist: see the customer's orders).
 * @property orderId The id of the order, once it is `PLACED`.
 * @property placedTotalCents What the order costs, once it is `PLACED`. It differs from [totalCents]
 * if the menu changed in the meantime.
 * @property failure Why it was `REFUSED`.
 */
@JsExport
@Serializable
@SerialName("ProposedOrderDTO")
data class ProposedOrderDTO(
  val restaurantId: String,
  val restaurantName: String,
  val lines: List<ProposedLineDTO>,
  val totalCents: Int,
  val status: String = "PROPOSED",
  val orderId: String? = null,
  val placedTotalCents: Int? = null,
  val failure: String? = null,
)

/**
 * One dish and how many of it.
 *
 * @property unitPriceCents The price on the menu, without variations.
 * @property reason Why the dish was chosen, written by a model.
 */
@JsExport
@Serializable
@SerialName("ProposedLineDTO")
data class ProposedLineDTO(
  val itemId: String,
  val name: String,
  val quantity: Int,
  val unitPriceCents: Int,
  val reason: String,
)
