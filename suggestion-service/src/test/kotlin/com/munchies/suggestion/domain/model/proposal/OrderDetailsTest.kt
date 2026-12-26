package com.munchies.suggestion.domain.model.proposal

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldNotContain
import java.time.Instant
import org.junit.jupiter.api.Test

class OrderDetailsTest {
  private val slot = Instant.parse("2026-12-26T19:00:00Z")
  private val delivery = OrderDetails.Delivery(
    slotStart = slot,
    address = "Via Roma 1",
    bellName = "Rossi",
    phone = "+39 0547 123456",
    lat = 44.14,
    lng = 12.24,
  )
  private val takeaway = OrderDetails.Takeaway(slot, "Ada")

  @Test
  fun `accepts complete details`() {
    listOf("123456", "+39 0547 123456", "1".repeat(20)).forEach {
      shouldNotThrowAny { delivery.copy(phone = it) }
    }
    shouldNotThrowAny { delivery.copy(lat = -90.0, lng = 180.0) }
    shouldNotThrowAny { takeaway.copy(customerName = "a".repeat(200)) }
  }

  @Test
  fun `refuses what is missing or malformed`() {
    listOf<() -> Any>(
      { delivery.copy(address = " ") },
      { delivery.copy(address = "a".repeat(201)) },
      { delivery.copy(bellName = "") },
      { delivery.copy(phone = "") },
      { delivery.copy(phone = "12345") },
      { delivery.copy(phone = "1".repeat(21)) },
      { delivery.copy(phone = "call me") },
      { delivery.copy(phone = " ".repeat(6)) },
      { delivery.copy(lat = 90.1) },
      { delivery.copy(lng = -180.1) },
      { delivery.copy(lat = Double.NaN) },
      { takeaway.copy(customerName = " ") },
      { takeaway.copy(customerName = "a".repeat(201)) },
    ).forEach { shouldThrow<IllegalArgumentException> { it() } }
  }

  @Test
  fun `its text does not reveal the customer`() {
    listOf("Roma", "Rossi", "0547", "44.14", "12.24").forEach {
      delivery.toString() shouldNotContain it
    }
    takeaway.toString() shouldNotContain "Ada"
  }
}
