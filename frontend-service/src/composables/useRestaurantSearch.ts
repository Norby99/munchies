// Restaurants by name or address, searched as the customer types; an empty text lists them all, up to
// the server's limit. Every search gets a number, so a slow, stale answer never replaces a newer one.

import { onBeforeUnmount, ref, watch } from 'vue'
import { useDebounceFn } from '@vueuse/core'

import * as restaurantsApi from '@/api/restaurants'
import type { Restaurant } from '@/types'

const DEBOUNCE_MS = 300

export function useRestaurantSearch() {
  const query = ref('')
  const results = ref<Restaurant[]>([])
  const searching = ref(false)
  const failed = ref(false)
  let lastRequest = 0

  async function search(): Promise<void> {
    const request = ++lastRequest
    searching.value = true
    failed.value = false
    try {
      const found = await restaurantsApi.searchRestaurants(query.value.trim(), null, [])
      if (request === lastRequest) results.value = found
    } catch {
      if (request !== lastRequest) return
      results.value = []
      failed.value = true
    } finally {
      if (request === lastRequest) searching.value = false
    }
  }

  watch(query, useDebounceFn(search, DEBOUNCE_MS))
  onBeforeUnmount(() => lastRequest++)
  search()

  return { query, results, searching, failed, search }
}
