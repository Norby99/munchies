// The browser's position, asked for only when locate() is called: the first call opens the
// browser's permission prompt, so call it from a click, never on page load.

import { ref } from 'vue'

import type { GeoLocation } from '@/api/restaurants'

/** `unsupported`: no geolocation in this browser. `unreadable`: refused, failed or too slow. */
export type GeolocationFailure = 'unsupported' | 'unreadable'

const TIMEOUT_MS = 10_000

/** About 100 m: enough to search around, without sending exactly where the customer is. */
export const AREA_DECIMALS = 3

export function useGeolocation() {
  const locating = ref(false)

  /**
   * Resolves to the position, with `decimals` decimals (6 is exact, 3 is about 100 m), or to the
   * reason there is none. Never rejects.
   */
  function locate(decimals = 6): Promise<GeoLocation | GeolocationFailure> {
    if (!navigator.geolocation) return Promise.resolve('unsupported')
    locating.value = true
    return new Promise((resolve) => {
      const finish = (result: GeoLocation | GeolocationFailure): void => {
        locating.value = false
        resolve(result)
      }
      navigator.geolocation.getCurrentPosition(
        ({ coords }) =>
          finish({ lat: Number(coords.latitude.toFixed(decimals)), lng: Number(coords.longitude.toFixed(decimals)) }),
        () => finish('unreadable'),
        { timeout: TIMEOUT_MS },
      )
    })
  }

  return { locating, locate }
}
