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
  /** Leaves out the slots without room for this many dishes. */
  dishes?: number
}

export interface TimeSlots {
  slots: AvailableSlot[]
  loading: boolean
  error: string | null
  /** False when the restaurant does not offer this order type (delivery not set up). */
  offered: boolean
  /** Set when no day can work for this address; null when it is only this day that is full. */
  unavailable: DeliveryUnavailableReason | null
  /** True when there are free slots, but none with room for all the dishes. */
  tooSmall: boolean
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
  const times = reactive<TimeSlots>({
    slots: [],
    loading: false,
    error: null,
    offered: true,
    unavailable: null,
    tooSmall: false,
  })
  let lastRequest = 0

  async function refresh(): Promise<void> {
    const request = ++lastRequest
    const asked = query()
    times.error = null
    times.unavailable = null
    times.tooSmall = false
    if (!asked) {
      times.slots = []
      times.offered = true
      times.loading = false
      return
    }
    times.loading = true
    try {
      const { restaurantId, date, orderType, location, dishes = 0 } = asked
      const availability = await scheduleApi.getAvailability(restaurantId, date, orderType, location)
      if (request !== lastRequest) return
      times.offered = availability.slotMinutes > 0
      times.slots = availability.ranges.filter((slot) => slot.remaining >= dishes)
      times.tooSmall = availability.ranges.length > 0 && times.slots.length === 0
      times.unavailable = availability.unavailableReason ?? null
    } catch (err) {
      if (request !== lastRequest) return
      times.slots = []
      // Only a refused question has a message meant for people: a failure carries internal details.
      const refused = err instanceof ApiError && err.code >= 400 && err.code < 500
      times.error = refused ? err.message : 'The available times could not be loaded. Try again in a moment.'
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
