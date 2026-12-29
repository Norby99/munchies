<script setup lang="ts">
// Where a restaurant is: a pin on a map, the browser's position, or typed coordinates, all showing
// the same point. The parent owns the point (v-model) and saves it.
//
// Text that is not a valid point yet ("44." or a latitude alone) never reaches the model. It is
// reported through `v-model:problem` instead, so that the parent can refuse to save rather than
// silently drop what was typed.
//
// Leaflet is driven directly, like MapZoneEditor.vue.

import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useResizeObserver } from '@vueuse/core'
import { LocateFixedIcon, XIcon } from '@lucide/vue'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

import { Button } from '@/components/ui/button'
import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { useGeolocation } from '@/composables/useGeolocation'
import type { GeoLocation } from '@/api/restaurants'

const props = defineProps<{
  /** The restaurant already has a saved position, which can be moved but not removed. */
  required?: boolean
}>()
const point = defineModel<GeoLocation | null>({ required: true })
const problem = defineModel<string | null>('problem', { required: true })

// Shown until there is a point (the area the project is developed in, as in MapZoneEditor.vue).
const DEFAULT_CENTER: L.LatLngTuple = [44.0, 12.6522]
const DEFAULT_ZOOM = 11
const POINT_ZOOM = 16
// About 10 cm.
const COORD_DECIMALS = 6

const latText = ref('')
const lngText = ref('')
const locationProblem = ref<string | null>(null)
const { locating, locate } = useGeolocation()

const mapElement = ref<HTMLDivElement | null>(null)
let map: L.Map | null = null
let marker: L.Marker | null = null

/** Replaces the point and whatever was typed. */
function replacePoint(next: GeoLocation | null): void {
  problem.value = null
  locationProblem.value = null
  point.value = next
  showText(next)
}

/** Takes a point from the map or the browser. */
function choose(lat: number, lng: number): void {
  replacePoint({ lat: Number(lat.toFixed(COORD_DECIMALS)), lng: Number(lng.toFixed(COORD_DECIMALS)) })
}

// Takes the point as a parameter: `point` itself changes only once the parent has re-rendered.
function showText(shown: GeoLocation | null): void {
  latText.value = shown ? String(shown.lat) : ''
  lngText.value = shown ? String(shown.lng) : ''
}

/** A coordinate within +-`max`, or null when `text` is not one. */
function coordinate(text: string, max: number): number | null {
  const value = Number(text)
  return text.trim() !== '' && Number.isFinite(value) && Math.abs(value) <= max ? value : null
}

function onTyped(): void {
  // Maps apps copy a place as "44.1391, 12.2431": accept the pair pasted into either field.
  const pair = [latText.value, lngText.value]
    .map((text) => /^\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*$/.exec(text))
    .find((match) => match !== null)
  if (pair) [, latText.value, lngText.value] = pair

  locationProblem.value = null
  if (latText.value.trim() === '' && lngText.value.trim() === '' && !props.required) {
    problem.value = null
    point.value = null
    return
  }
  const lat = coordinate(latText.value, 90)
  const lng = coordinate(lngText.value, 180)
  if (lat === null || lng === null) {
    problem.value = 'Enter a latitude from -90 to 90 and a longitude from -180 to 180, like 44.1391 and 12.2431.'
    return
  }
  problem.value = null
  point.value = { lat, lng }
}

async function useCurrentPosition(): Promise<void> {
  const found = await locate()
  if (found === 'unsupported') locationProblem.value = 'This browser cannot share its position: click the map instead.'
  else if (found === 'unreadable') locationProblem.value = 'Your position could not be read: click the map instead.'
  else choose(found.lat, found.lng)
}

function pinIcon(): L.DivIcon {
  return L.divIcon({
    className: '',
    html: '<span class="block size-5 rounded-full border-[3px] border-background bg-foreground shadow-md"></span>',
    iconSize: [20, 20],
    iconAnchor: [10, 10],
  })
}

function syncMarker(): void {
  if (!map) return
  if (!point.value) {
    marker?.remove()
    marker = null
    return
  }
  const at: L.LatLngTuple = [point.value.lat, point.value.lng]
  if (marker) {
    marker.setLatLng(at)
  } else {
    marker = L.marker(at, { icon: pinIcon(), draggable: true, keyboard: false })
      .bindTooltip('Restaurant: drag to move', { direction: 'top', offset: [0, -12] })
      .on('dragend', () => {
        const { lat, lng } = marker!.getLatLng()
        choose(lat, lng)
      })
      .addTo(map)
  }
  // Typed coordinates and the browser's position may be anywhere: bring the pin into view.
  if (!map.getBounds().contains(at)) map.setView(at, POINT_ZOOM)
}

onMounted(() => {
  showText(point.value)
  if (!mapElement.value) return
  map = L.map(mapElement.value, { scrollWheelZoom: false })
  if (point.value) map.setView([point.value.lat, point.value.lng], POINT_ZOOM)
  else map.setView(DEFAULT_CENTER, DEFAULT_ZOOM)
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; OpenStreetMap contributors',
  }).addTo(map)
  // wrap(): after panning around the world a click can have a longitude beyond 180.
  map.on('click', (e: L.LeafletMouseEvent) => {
    const { lat, lng } = e.latlng.wrap()
    choose(lat, lng)
  })
  syncMarker()
})

watch(point, syncMarker)

// Leaflet measures its container once; tell it whenever the layout changes its size.
useResizeObserver(mapElement, () => map?.invalidateSize())

onBeforeUnmount(() => {
  map?.remove()
  map = null
  marker = null
})
</script>

<template>
  <div class="flex flex-col gap-3">
    <!-- `isolate` keeps Leaflet's high z-indexes below the app's dialogs and menus. -->
    <div class="isolate h-56 w-full overflow-hidden rounded-xl border">
      <div ref="mapElement" class="size-full" role="region" aria-label="Map: click to place the restaurant"></div>
    </div>
    <div class="grid grid-cols-2 gap-3">
      <Field :data-invalid="!!problem || undefined">
        <FieldLabel for="location-lat">Latitude</FieldLabel>
        <Input
          id="location-lat"
          v-model="latText"
          class="h-10"
          inputmode="decimal"
          placeholder="44.1391"
          autocomplete="off"
          :aria-invalid="!!problem || undefined"
          @update:model-value="onTyped"
        />
      </Field>
      <Field :data-invalid="!!problem || undefined">
        <FieldLabel for="location-lng">Longitude</FieldLabel>
        <Input
          id="location-lng"
          v-model="lngText"
          class="h-10"
          inputmode="decimal"
          placeholder="12.2431"
          autocomplete="off"
          :aria-invalid="!!problem || undefined"
          @update:model-value="onTyped"
        />
      </Field>
    </div>
    <FieldError v-if="problem ?? locationProblem">{{ problem ?? locationProblem }}</FieldError>
    <div class="flex flex-wrap gap-2">
      <Button type="button" variant="outline" :disabled="locating" @click="useCurrentPosition">
        <Spinner v-if="locating" data-icon="inline-start" />
        <LocateFixedIcon v-else data-icon="inline-start" />
        Use my position
      </Button>
      <Button v-if="point && !required" type="button" variant="ghost" @click="replacePoint(null)">
        <XIcon data-icon="inline-start" /> Remove position
      </Button>
    </div>
    <FieldDescription>
      Click the map to place the pin, drag it to adjust, or paste coordinates from a maps app. Use your position only
      if you are at the restaurant.
    </FieldDescription>
  </div>
</template>
