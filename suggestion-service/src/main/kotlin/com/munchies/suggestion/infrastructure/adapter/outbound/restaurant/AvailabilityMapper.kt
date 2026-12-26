package com.munchies.suggestion.infrastructure.adapter.outbound.restaurant

import com.munchies.restaurant.infrastructure.adapter.dto.ValidityDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityType
import com.munchies.suggestion.domain.model.Availability
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay

/**
 * Reads a rule as restaurant-service writes it, or returns null for one that always holds. Throws
 * if a value is missing or cannot be read.
 */
internal fun ValidityDto.toAvailability(): Availability? = when (type) {
  ValidityType.PERIOD -> Availability.Period(date("start"), date("end"))
  ValidityType.FROM -> Availability.Period(date("start"), LocalDate.MAX)
  ValidityType.UNTIL -> Availability.Period(LocalDate.MIN, date("end"))
  ValidityType.YEARLY -> Availability.Yearly(monthDay("start"), monthDay("end"))
  ValidityType.HOURS -> Availability.Hours(time("start"), time("end"))
  ValidityType.WEEKLY -> Availability.Weekly(
    value.getValue("days").split(",").filter { it.isNotEmpty() }
      .map { DayOfWeek.of(it.toInt()) }
      .toSet(),
  )
  ValidityType.ALWAYS -> null
}

private fun ValidityDto.date(key: String) = LocalDate.parse(value.getValue(key))

private fun ValidityDto.time(key: String) = LocalTime.parse(value.getValue(key))

private fun ValidityDto.monthDay(key: String) =
  MonthDay.of(value.getValue("${key}Month").toInt(), value.getValue("${key}Day").toInt())
