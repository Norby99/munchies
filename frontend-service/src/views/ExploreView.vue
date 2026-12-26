<script setup lang="ts">
// Customer restaurant search: a search box over GET /restaurants/?q=, matched by name or address
// (ignoring case), with the results as cards that open the restaurant page. An empty search lists
// every restaurant. Results are sorted by name and capped server-side (SEARCH_LIMIT).
//
// "Near me" keeps only the restaurants around the customer, nearest first. The position is asked
// for on click, rounded to about 100 m, and kept in memory only: never in the URL, which ends up
// in the browser history and in shared links.
//
// "Cuisine" keeps the restaurants that have at least one of the chosen ones.
//
// The text and the cuisines live in the URL (?q=&cuisine=PIZZA,SUSHI), so a search survives a reload
// and the back button returns to the same results. Typing is debounced; every request carries a sequence number so a slow, stale
// answer never replaces a newer one.

import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDebounceFn } from '@vueuse/core'
import { ChevronDownIcon, ChevronRightIcon, LocateFixedIcon, MapPinIcon, PhoneIcon, SearchIcon, SearchXIcon, ShoppingBagIcon, StoreIcon, UtensilsIcon, XIcon } from '@lucide/vue'

import CuisineBadges from '@/components/CuisineBadges.vue'
import PageHeader from '@/components/PageHeader.vue'
import StateBlock from '@/components/StateBlock.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import {
  DropdownMenu,
  DropdownMenuCheckboxItem,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { Toggle } from '@/components/ui/toggle'
import { ApiError } from '@/api/client'
import * as restaurantsApi from '@/api/restaurants'
import { useGeolocation } from '@/composables/useGeolocation'
import { CUISINES, cuisineLabel, isCuisine } from '@/lib/cuisines'
import type { Cuisine } from '@/lib/cuisines'
import { useCartStore } from '@/stores/cart'
import type { LoadStatus, Restaurant } from '@/types'

const DEBOUNCE_MS = 300
const NEAR_RADIUS_KM = 1
/** About 100 m: enough to search around, without sending exactly where the customer is. */
const POSITION_DECIMALS = 3

const route = useRoute()
const router = useRouter()
const cart = useCartStore()

const initial = typeof route.query.q === 'string' ? route.query.q : ''
const query = ref(initial)
// The text the shown results belong to, used by the empty state and the result count.
const searched = ref(initial)
// The cuisines to search for, none meaning any; and those the shown results belong to. Names in the
// URL that are not cuisines (an old or mistyped link) are ignored: the API would refuse the search.
const cuisines = ref<Cuisine[]>(
  typeof route.query.cuisine === 'string' ? route.query.cuisine.split(',').filter(isCuisine) : [],
)
const searchedCuisines = ref<Cuisine[]>([])
// The area to search around the customer, or null to search everywhere; and the radius the shown
// results belong to.
const near = ref<restaurantsApi.NearFilter | null>(null)
const searchedRadiusKm = ref<number | null>(null)
const nearProblem = ref<string | null>(null)
const { locating, locate } = useGeolocation()
const results = ref<Restaurant[]>([])
const status = ref<LoadStatus>('loading')
const errorMessage = ref<string | null>(null)
// True while a new search runs over results already on screen: they stay visible, dimmed.
const refreshing = ref(false)

const capped = computed(() => results.value.length >= restaurantsApi.SEARCH_LIMIT)
const summary = computed(() => {
  const n = results.value.length
  const what = `${n}${capped.value ? '+' : ''} ${n === 1 ? 'restaurant' : 'restaurants'}`
  const matching = searched.value.trim() ? ` matching "${searched.value.trim()}"` : ''
  const within = searchedRadiusKm.value === null ? '' : ` within ${searchedRadiusKm.value} km of you`
  return what + matching + serving.value + within
})
// " serving Pizza or Sushi", or nothing when any cuisine will do.
const serving = computed(() =>
  searchedCuisines.value.length ? ` serving ${searchedCuisines.value.map(cuisineLabel).join(' or ')}` : '',
)

// "Nothing nearby" with a wider search on offer; "nothing matches" after a search; "nobody yet"
// when even the full list is empty.
const emptyState = computed(() => {
  const text = searched.value.trim()
  const radius = searchedRadiusKm.value
  if (radius !== null) {
    const canWiden = radius < restaurantsApi.MAX_SEARCH_RADIUS_KM
    return {
      title: 'No restaurants nearby',
      body: `${text ? `Nothing matches "${text}"` : 'There are no restaurants'}${serving.value} within ${radius} km of you.`,
      icon: SearchXIcon,
      action: canWiden ? `Search within ${restaurantsApi.MAX_SEARCH_RADIUS_KM} km` : 'Search everywhere',
      run: canWiden ? widenSearch : searchEverywhere,
    }
  }
  if (serving.value) {
    return {
      title: 'No restaurants found',
      body: `${text ? `Nothing matches "${text}"` : 'There are no restaurants'}${serving.value}.`,
      icon: SearchXIcon,
      action: 'Search any cuisine',
      run: () => setCuisines([]),
    }
  }
  return text
    ? {
        title: 'No restaurants found',
        body: `Nothing matches "${text}". Try another name or part of the address.`,
        icon: SearchXIcon,
        action: 'Clear search',
        run: clearSearch,
      }
    : {
        title: 'No restaurants yet',
        body: 'No restaurant has joined Munchies yet: come back soon.',
        icon: StoreIcon,
        action: undefined,
        run: clearSearch,
      }
})

let requestSeq = 0

async function runSearch(text: string): Promise<void> {
  const request = ++requestSeq
  const area = near.value
  const wanted = cuisines.value
  errorMessage.value = null
  if (status.value === 'ready' || status.value === 'empty') refreshing.value = true
  else status.value = 'loading'
  try {
    const found = await restaurantsApi.searchRestaurants(text.trim(), area, wanted)
    if (request !== requestSeq) return
    results.value = found
    searched.value = text
    searchedCuisines.value = wanted
    searchedRadiusKm.value = area?.radiusKm ?? null
    status.value = found.length === 0 ? 'empty' : 'ready'
  } catch (err) {
    if (request !== requestSeq) return
    errorMessage.value = err instanceof ApiError ? err.message : null
    status.value = 'error'
  } finally {
    if (request === requestSeq) refreshing.value = false
  }
}

/** Searches, keeping the URL in step without adding a history entry per keystroke. */
function searchFor(text: string): void {
  router.replace({
    query: { ...route.query, q: text.trim() || undefined, cuisine: cuisines.value.join(',') || undefined },
  })
  runSearch(text)
}

const debouncedSearch = useDebounceFn(searchFor, DEBOUNCE_MS)

watch(query, (text) => debouncedSearch(text))
onMounted(() => runSearch(query.value))

function clearSearch(): void {
  query.value = ''
}

function setCuisines(wanted: Cuisine[]): void {
  cuisines.value = wanted
  searchFor(query.value)
}

function toggleCuisine(cuisine: Cuisine): void {
  const chosen = cuisines.value
  setCuisines(chosen.includes(cuisine) ? chosen.filter((c) => c !== cuisine) : [...chosen, cuisine])
}

async function searchNearMe(): Promise<void> {
  nearProblem.value = null
  const found = await locate(POSITION_DECIMALS)
  if (found === 'unsupported') {
    nearProblem.value = 'This browser cannot share your position: search by name or address instead.'
  } else if (found === 'unreadable') {
    nearProblem.value = 'Your position could not be read: allow it in the browser, or search by name or address.'
  } else {
    near.value = { ...found, radiusKm: NEAR_RADIUS_KM }
    await runSearch(query.value)
  }
}

function searchEverywhere(): void {
  near.value = null
  runSearch(query.value)
}

function widenSearch(): void {
  if (!near.value) return
  near.value = { ...near.value, radiusKm: restaurantsApi.MAX_SEARCH_RADIUS_KM }
  runSearch(query.value)
}

function open(restaurant: Restaurant): void {
  router.push({ name: 'restaurant-detail', params: { restaurantId: restaurant.id } })
}
</script>

<template>
  <div>
    <PageHeader eyebrow="Order" title="Find a restaurant" description="Search by name, address or cuisine, or see what is near you." />

    <div class="mb-6 flex max-w-xl flex-col gap-2">
      <div class="flex flex-wrap gap-2">
        <div class="relative min-w-60 flex-1">
          <SearchIcon class="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
          <Input
            v-model="query"
            type="search"
            class="h-11 pr-10 pl-9 [&::-webkit-search-cancel-button]:hidden"
            placeholder="Pizzeria, sushi, Via Roma..."
            aria-label="Search restaurants by name or address"
            autocomplete="off"
            maxlength="100"
          />
          <Button
            v-if="query"
            type="button"
            variant="ghost"
            size="icon-sm"
            class="absolute top-1/2 right-1.5 -translate-y-1/2"
            aria-label="Clear search"
            @click="clearSearch"
          >
            <XIcon />
          </Button>
        </div>
        <Toggle
          variant="outline"
          class="h-11 px-3 data-[state=on]:border-primary data-[state=on]:bg-primary data-[state=on]:text-primary-foreground"
          :model-value="near !== null"
          :disabled="locating"
          @update:model-value="near ? searchEverywhere() : searchNearMe()"
        >
          <Spinner v-if="locating" data-icon="inline-start" />
          <LocateFixedIcon v-else data-icon="inline-start" />
          Near me
        </Toggle>
        <DropdownMenu>
          <DropdownMenuTrigger as-child>
            <Button type="button" :variant="cuisines.length ? 'default' : 'outline'" class="h-11 px-3">
              <UtensilsIcon data-icon="inline-start" />
              Cuisine<template v-if="cuisines.length"> ({{ cuisines.length }})</template>
              <ChevronDownIcon data-icon="inline-end" />
            </Button>
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end" class="max-h-80 w-48">
            <!-- .prevent keeps the menu open, to choose several. -->
            <DropdownMenuCheckboxItem
              v-for="cuisine in CUISINES"
              :key="cuisine"
              :model-value="cuisines.includes(cuisine)"
              @update:model-value="toggleCuisine(cuisine)"
              @select.prevent
            >
              {{ cuisineLabel(cuisine) }}
            </DropdownMenuCheckboxItem>
            <template v-if="cuisines.length">
              <DropdownMenuSeparator />
              <DropdownMenuItem @select="setCuisines([])"><XIcon /> Any cuisine</DropdownMenuItem>
            </template>
          </DropdownMenuContent>
        </DropdownMenu>
      </div>
      <p v-if="nearProblem" class="text-sm text-destructive" role="alert">{{ nearProblem }}</p>
    </div>

    <StateBlock
      :status="status"
      :error-message="errorMessage"
      :empty-title="emptyState.title"
      :empty-body="emptyState.body"
      :empty-icon="emptyState.icon"
      :empty-action-label="emptyState.action"
      @retry="runSearch(query)"
      @empty-action="emptyState.run()"
    >
      <p class="mb-3 flex items-center gap-2 text-sm text-muted-foreground" role="status">
        <Spinner v-if="refreshing" class="size-3.5" />
        {{ summary }}
      </p>
      <ul :class="['grid gap-4 sm:grid-cols-2 xl:grid-cols-3 transition-opacity', refreshing ? 'opacity-60' : '']">
        <li v-for="restaurant in results" :key="restaurant.id">
          <Card
            class="group h-full cursor-pointer transition-colors hover:border-primary/40 focus-within:border-primary/40"
            @click="open(restaurant)"
          >
            <CardHeader>
              <div class="flex items-center gap-3">
                <span class="grid size-10 shrink-0 place-items-center rounded-xl bg-accent text-accent-foreground">
                  <StoreIcon class="size-5" aria-hidden="true" />
                </span>
                <div class="min-w-0 flex-1">
                  <CardTitle class="truncate text-lg font-bold">
                    <!-- The link is the accessible target; the whole card is clickable for the mouse. -->
                    <RouterLink
                      :to="{ name: 'restaurant-detail', params: { restaurantId: restaurant.id } }"
                      class="outline-none focus-visible:underline"
                      @click.stop
                    >
                      {{ restaurant.name }}
                    </RouterLink>
                  </CardTitle>
                  <Badge v-if="cart.restaurantId === restaurant.id && !cart.isEmpty" variant="secondary" class="mt-1">
                    <ShoppingBagIcon data-icon="inline-start" /> Your bag
                  </Badge>
                </div>
                <ChevronRightIcon
                  class="size-5 shrink-0 text-muted-foreground transition-transform group-hover:translate-x-0.5"
                  aria-hidden="true"
                />
              </div>
            </CardHeader>
            <CardContent class="flex flex-col gap-3">
              <CuisineBadges :cuisines="restaurant.cuisines" />
              <ul class="flex flex-col gap-2 text-sm text-muted-foreground">
                <li class="flex items-center gap-2">
                  <MapPinIcon class="size-4 shrink-0" aria-hidden="true" /><span class="truncate">{{ restaurant.address }}</span>
                </li>
                <li class="flex items-center gap-2"><PhoneIcon class="size-4 shrink-0" aria-hidden="true" />{{ restaurant.phone }}</li>
              </ul>
            </CardContent>
          </Card>
        </li>
      </ul>
      <p v-if="capped" class="mt-4 text-sm text-muted-foreground">
        Showing the first {{ restaurantsApi.SEARCH_LIMIT }} {{ searchedRadiusKm === null ? 'by name' : 'by distance' }}: type more to narrow the list.
      </p>
    </StateBlock>
  </div>
</template>
