package com.munchies.suggestion.application.port.inbound.command

/**
 * Input of [com.munchies.suggestion.application.port.inbound.ConfirmProposal]. It holds the
 * customer's contacts, which `toString` leaves out: never store them or log them.
 *
 * @property orders The restaurants to confirm. The others stay as they are.
 * @property customerName Needed by takeaway orders.
 * @property deliveryAddress Needed by deliveries, with [bellName], [customerPhone], [lat] and [lng].
 */
data class ConfirmProposalCommand(
  val userId: String,
  val proposalId: String,
  val orders: List<ConfirmedOrder>,
  val customerName: String = "",
  val customerPhone: String = "",
  val deliveryAddress: String = "",
  val bellName: String = "",
  val lat: Double? = null,
  val lng: Double? = null,
) {
  override fun toString() = "ConfirmProposalCommand(proposalId=$proposalId, orders=$orders)"

  /**
   * How and when to receive the order of one restaurant.
   *
   * @property orderType `DELIVERY` or `TAKEAWAY`.
   * @property slotStartEpochMs Start of a slot offered by scheduler-service, in milliseconds since
   * epoch.
   */
  data class ConfirmedOrder(
    val restaurantId: String,
    val orderType: String,
    val slotStartEpochMs: String,
  )
}
