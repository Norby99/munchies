package com.munchies.suggestion.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/**
 * One rule on when a menu can be ordered from, with the meaning restaurant-service gives it. Every
 * range includes both its ends. A menu can have several rules, and all of them must hold.
 *
 * Moments are in the restaurants' local time.
 */
sealed interface Availability {
  fun holdsAt(moment: LocalDateTime): Boolean

  /**
   * Every day from [start] to [end], past midnight if [end] comes first. Counted in whole minutes,
   * as on the restaurant page: a menu that ends at 14:30 is available until 14:30:59.
   */
  data class Hours(val start: LocalTime, val end: LocalTime) : Availability {
    override fun holdsAt(moment: LocalDateTime): Boolean =
      moment.toLocalTime().truncatedTo(ChronoUnit.MINUTES).isWithin(start, end)
  }

  data class Period(val start: LocalDate, val end: LocalDate) : Availability {
    override fun holdsAt(moment: LocalDateTime): Boolean = moment.toLocalDate() in start..end
  }

  /** The same days every year, past new year if [end] comes first. */
  data class Yearly(val start: MonthDay, val end: MonthDay) : Availability {
    override fun holdsAt(moment: LocalDateTime): Boolean =
      MonthDay.from(moment).isWithin(start, end)
  }

  data class Weekly(val days: Set<DayOfWeek>) : Availability {
    override fun holdsAt(moment: LocalDateTime): Boolean = moment.dayOfWeek in days
  }

  /** Stands for a rule that could not be understood: safer closed than open by mistake. */
  data object Never : Availability {
    override fun holdsAt(moment: LocalDateTime): Boolean = false
  }
}

/** Whether this is in a range that starts over after its last value, like hours or days of a year. */
private fun <T : Comparable<T>> T.isWithin(start: T, end: T): Boolean =
  if (start <= end) this in start..end else this >= start || this <= end
