// The time slots a restaurant can still take on one day, from scheduler-service. They are read again
// whenever the question changes, and a chosen slot that is no longer offered is unselected.
//
// Every read gets a sequence number, so a slow, stale answer never overwrites a newer one.

import { reactive, watch, type Ref } from 'vue'

import { ApiError } from '@/api/client'
import * as scheduleApi from '@/api/schedule'
import type { AvailableSlot, DeliveryUnavailableReason, GeoPoint } from '@/api/schedule'
import { toDateInput } from '@/utils/time'

// Days offered. The restaurant may allow fewer (its maxAdvanceDays): those days then simply come back
// with no slots.
const DAYS_AHEAD = 7

export interface SlotQuery {
  restaurantId: string
  /** "YYYY-MM-DD". */
  date: string
  orderType: 'DELIVERY' | 'TAKEAWAY'
  /** Required for DELIVERY: a trip must be able to reach it. */
  location?: GeoPoint
}

export interface TimeSlots {
  slots: AvailableSlot[]
  loading: boolean
  error: string | null
  /** False when the restaurant does not offer this order type (delivery not set up). */
  offered: boolean
  /** Set when no day can work for this address; null when it is only this day that is full. */
  unavailable: DeliveryUnavailableReason | null
}

/** The days to choose from, starting today. */
export function bookableDays(): { value: string; label: string }[] {
  const dayFormat = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric' })
  return Array.from({ length: DAYS_AHEAD }, (_, i) => {
    const d = new Date()
    d.setDate(d.getDate() + i)
    return { value: toDateInput(d), label: i === 0 ? 'Today' : i === 1 ? 'Tomorrow' : dayFormat.format(d) }
  })
}

/**
 * @param query What to ask, or null while something is missing (e.g. the position of a delivery).
 * @param chosen Start of the chosen slot, in epoch ms as a string (toggle values are strings); '' = none.
 */
export function useTimeSlots(query: () => SlotQuery | null, chosen: Ref<string>) {
  const times = reactive<TimeSlots>({ slots: [], loading: false, error: null, offered: true, unavailable: null })
  let lastRequest = 0

  async function refresh(): Promise<void> {
    const request = ++lastRequest
    const asked = query()
    times.error = null
    times.unavailable = null
    if (!asked) {
      times.slots = []
      times.offered = true
      times.loading = false
      return
    }
    times.loading = true
    try {
      const { restaurantId, date, orderType, location } = asked
      const availability = await scheduleApi.getAvailability(restaurantId, date, orderType, location)
      if (request !== lastRequest) return
      times.offered = availability.slotMinutes > 0
      times.slots = availability.ranges
      times.unavailable = availability.unavailableReason ?? null
    } catch (err) {
      if (request !== lastRequest) return
      times.slots = []
      times.error = err instanceof ApiError ? err.message : 'The available times could not be loaded.'
    } finally {
      if (request === lastRequest) {
        times.loading = false
        if (!times.slots.some((slot) => String(slot.startEpochMs) === chosen.value)) chosen.value = ''
      }
    }
  }

  // Compared by content: the getter builds a new object every time.
  watch(() => JSON.stringify(query()), refresh, { immediate: true })

  return { times, refresh }
}
