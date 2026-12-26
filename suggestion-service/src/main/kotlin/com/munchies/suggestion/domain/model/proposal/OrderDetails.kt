package com.munchies.suggestion.domain.model.proposal

import java.time.Instant

/**
 * How and when a customer wants to receive an order. It holds personal data, which is only passed
 * on: never store it or log it. `toString` leaves it out.
 */
sealed interface OrderDetails {
  /** Start of the time slot. Whether it can be booked is up to scheduler-service. */
  val slotStart: Instant

  data class Delivery(
    override val slotStart: Instant,
    val address: String,
    val bellName: String,
    val phone: String,
    val lat: Double,
    val lng: Double,
  ) : OrderDetails {
    init {
      requireText(address, "address")
      requireText(bellName, "name on the doorbell")
      require(PHONE.matches(phone.trim())) { "A delivery needs a valid phone number" }
      require(lat in -MAX_LAT..MAX_LAT && lng in -MAX_LNG..MAX_LNG) {
        "A delivery needs a valid position"
      }
    }

    override fun toString() = "Delivery(slotStart=$slotStart)"
  }

  data class Takeaway(
    override val slotStart: Instant,
    val customerName: String,
  ) : OrderDetails {
    init {
      requireText(customerName, "customer name")
    }

    override fun toString() = "Takeaway(slotStart=$slotStart)"
  }

  private companion object {
    private const val MAX_TEXT_LENGTH = 200
    private const val MAX_LAT = 90.0
    private const val MAX_LNG = 180.0

    /** The same rule as the checkout page. */
    private val PHONE = Regex("""\+?[0-9 ]{6,20}""")

    private fun requireText(text: String, name: String) =
      require(text.isNotBlank() && text.length <= MAX_TEXT_LENGTH) {
        "The $name must have between 1 and $MAX_TEXT_LENGTH characters"
      }
  }
}
