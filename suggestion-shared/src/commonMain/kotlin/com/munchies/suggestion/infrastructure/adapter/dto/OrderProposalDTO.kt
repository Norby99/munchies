package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Orders proposed to a customer. Nothing is ordered yet.
 *
 * @property status `PROPOSED`, `DISCARDED` or `EXPIRED`.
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

/** The part of a proposal that one restaurant would prepare. */
@JsExport
@Serializable
@SerialName("ProposedOrderDTO")
data class ProposedOrderDTO(
  val restaurantId: String,
  val restaurantName: String,
  val lines: List<ProposedLineDTO>,
  val totalCents: Int,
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
