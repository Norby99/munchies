package com.munchies.suggestion.domain.model

import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.jupiter.api.Test

class MenuItemTest {
  private val saturdayNoon = LocalDateTime.parse("2026-12-26T12:00:00")
  private val lunch = Availability.Hours(LocalTime.of(12, 0), LocalTime.of(14, 0))

  private fun item(price: Double = 9.5, vararg availability: Availability) =
    MenuItem(MenuItemId("item-1"), "Pizza", "Margherita", price, availability.toList())

  @Test
  fun `an item without rules is always available`() {
    item().isAvailableAt(saturdayNoon) shouldBe true
  }

  @Test
  fun `an item is available only when all its rules hold`() {
    val weekendLunch = item(9.5, lunch, Availability.Weekly(setOf(DayOfWeek.SATURDAY)))

    weekendLunch.isAvailableAt(saturdayNoon) shouldBe true
    weekendLunch.isAvailableAt(saturdayNoon.plusHours(3)) shouldBe false
    weekendLunch.isAvailableAt(saturdayNoon.plusDays(1)) shouldBe false
    item(9.5, lunch, Availability.Never).isAvailableAt(saturdayNoon) shouldBe false
  }

  @Test
  fun `the price in cents is exact`() {
    mapOf(0.0 to 0, 9.5 to 950, 12.0 to 1200, 19.99 to 1999, 1.15 to 115, 0.29 to 29)
      .forEach { (price, cents) -> item(price).priceCents shouldBe cents }
  }

  @Test
  fun `a price that is not an amount in cents has none`() {
    listOf(9.999, -1.0, 1e12, Double.NaN).forEach { item(it).priceCents shouldBe null }
  }
}
