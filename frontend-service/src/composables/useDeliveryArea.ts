// Where a restaurant delivers, for customers: a circle around its position. Mirrors the rule
// scheduler-service applies when it offers delivery slots (planDeliveryPlacement there):
// - no position or no capacity policy: the restaurant does not deliver at all (area is null);
// - otherwise a delivery needs a round trip within maxTripKmBudget, so the delivery range is a
//   circle of half that budget around the restaurant (straight-line distance, as the scheduler
//   measures it).
// The manager's delivery zones come along too, shown to customers as the restaurant's preferred
// areas: deliveries there may share a driver with others (scheduler-service batches only within a
// zone). They never limit where the restaurant delivers: the circle does. They are extra
// information, so failing to load them leaves the map without them instead of without the circle.
//
// Loaded once per restaurant: the range changes only when the manager edits it, which is not
// worth a refresh while the customer is looking at the page.

import { ref, toValue, watch, type MaybeRefOrGetter } from 'vue'

import * as restaurantsApi from '@/api/restaurants'
import type { DeliveryZone, GeoLocation } from '@/api/restaurants'

export interface DeliveryArea {
  origin: GeoLocation
  /** Straight-line delivery range from the restaurant. */
  radiusKm: number
  /** The manager's zones, where deliveries may be grouped. Empty when there are none. */
  zones: DeliveryZone[]
}

export type DeliveryAreaState = 'loading' | 'ready' | 'none' | 'error'

export function useDeliveryArea(restaurantId: MaybeRefOrGetter<string>) {
  const area = ref<DeliveryArea | null>(null)
  const state = ref<DeliveryAreaState>('loading')
  // Guards against a slow answer for a previous restaurant overwriting the current one.
  let generation = 0

  async function load(): Promise<void> {
    const id = toValue(restaurantId)
    const requested = ++generation
    state.value = 'loading'
    area.value = null
    try {
      const [origin, policy, zones] = await Promise.all([
        restaurantsApi.getLocation(id),
        restaurantsApi.getCapacityPolicy(id),
        restaurantsApi.getDeliveryZones(id).catch((): DeliveryZone[] => []),
      ])
      if (requested !== generation) return
      if (!origin || !policy) {
        state.value = 'none'
        return
      }
      area.value = { origin, radiusKm: policy.maxTripKmBudget / 2, zones }
      state.value = 'ready'
    } catch {
      if (requested === generation) state.value = 'error'
    }
  }

  watch(() => toValue(restaurantId), load, { immediate: true })

  return { area, state, reload: load }
}
