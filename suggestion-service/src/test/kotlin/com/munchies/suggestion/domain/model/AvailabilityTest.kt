package com.munchies.suggestion.domain.model

import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay
import org.junit.jupiter.api.Test

class AvailabilityTest {
  private fun at(text: String): LocalDateTime = LocalDateTime.parse(text)

  private fun Availability.shouldHoldOnlyAt(open: List<String>, closed: List<String>) {
    open.filterNot { holdsAt(at(it)) } shouldBe emptyList()
    closed.filter { holdsAt(at(it)) } shouldBe emptyList()
  }

  @Test
  fun `hours hold from the first to the last minute, both included`() {
    Availability.Hours(LocalTime.of(12, 0), LocalTime.of(14, 30)).shouldHoldOnlyAt(
      open = listOf("2026-12-26T12:00:00", "2026-12-26T14:30:59"),
      closed = listOf("2026-12-26T11:59:59", "2026-12-26T14:31:00"),
    )
  }

  @Test
  fun `hours can cross midnight`() {
    Availability.Hours(LocalTime.of(22, 0), LocalTime.of(2, 0)).shouldHoldOnlyAt(
      open = listOf("2026-12-26T22:00:00", "2026-12-26T23:59:59", "2026-12-27T00:00:00"),
      closed = listOf("2026-12-26T21:59:59", "2026-12-26T02:01:00"),
    )
  }

  @Test
  fun `a period holds on its first and last day, for the whole day`() {
    Availability.Period(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)).shouldHoldOnlyAt(
      open = listOf("2026-10-01T00:00:00", "2026-10-31T23:59:59"),
      closed = listOf("2026-09-30T23:59:59", "2026-11-01T00:00:00"),
    )
  }

  @Test
  fun `a yearly period holds every year and can cross new year`() {
    Availability.Yearly(MonthDay.of(6, 1), MonthDay.of(8, 31)).shouldHoldOnlyAt(
      open = listOf("2026-06-01T00:00:00", "2030-08-31T23:59:59"),
      closed = listOf("2026-05-31T23:59:59", "2026-09-01T00:00:00"),
    )
    Availability.Yearly(MonthDay.of(12, 1), MonthDay.of(1, 6)).shouldHoldOnlyAt(
      open = listOf("2026-12-01T00:00:00", "2027-01-06T12:00:00"),
      closed = listOf("2026-11-30T12:00:00", "2027-01-07T00:00:00"),
    )
  }

  @Test
  fun `weekly days hold on those days only`() {
    // 2026-12-26 is a Saturday.
    Availability.Weekly(setOf(DayOfWeek.SATURDAY)).shouldHoldOnlyAt(
      open = listOf("2026-12-26T00:00:00"),
      closed = listOf("2026-12-25T12:00:00", "2026-12-27T00:00:00"),
    )
  }
}
