package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The orders of a proposal that a customer confirms, and how to reach them. The details are shared by
 * all the orders, and only those that their types need are required.
 *
 * @property userId Set by gateway-service from the JWT, whatever the client sends.
 * @property orders The restaurants to confirm, each once. The others can be confirmed later.
 * @property customerName Needed by takeaway orders.
 * @property customerPhone Needed by deliveries, as the next four.
 */
@JsExport
@Serializable
@SerialName("ConfirmProposalDTO")
data class ConfirmProposalDTO(
  val userId: String = "",
  val orders: List<ConfirmedOrderDTO>,
  val customerName: String = "",
  val customerPhone: String = "",
  val deliveryAddress: String = "",
  val bellName: String = "",
  val lat: Double? = null,
  val lng: Double? = null,
)

/**
 * How and when to receive the order of one restaurant.
 *
 * @property orderType `DELIVERY` or `TAKEAWAY`.
 * @property slotStartEpochMs Start of a slot offered by scheduler-service, in milliseconds since
 * epoch. A string, as the times of an order are.
 */
@JsExport
@Serializable
@SerialName("ConfirmedOrderDTO")
data class ConfirmedOrderDTO(
  val restaurantId: String,
  val orderType: String,
  val slotStartEpochMs: String,
)
