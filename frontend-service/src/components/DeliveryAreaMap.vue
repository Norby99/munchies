<script setup lang="ts">
// Read-only map of where a restaurant delivers, for customers: the restaurant's pin, the circle of
// its delivery range (see useDeliveryArea) and, dashed, the manager's delivery zones, shown as
// preferred areas (deliveries there may share a trip). Optionally the customer's own position, so
// they can see at a glance whether they are inside. A legend in the bottom-right corner names
// each mark, and the zones are named in their tooltips. Zones that overlap or touch are drawn as
// one merged area (utils/preferredZones.ts): the manager's split does not matter to a customer.
//
// Leaflet is driven directly, like DeliveryTracking.vue and MapZoneEditor.vue. The circle is
// styled with theme classes (CSS overrides the SVG presentation attributes Leaflet sets), so they
// follow the light and dark themes. Zones are dashed and all in one colour: for a customer they
// mean one thing (preferred), so they need one legend entry, in a colour of their own (the
// customer's dot is `info`); the dashes set them apart from the solid range without relying on
// colour alone.

import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useResizeObserver } from '@vueuse/core'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

import type { GeoLocation } from '@/api/restaurants'
import type { DeliveryArea } from '@/composables/useDeliveryArea'
import { preferredAreas } from '@/utils/preferredZones'

const props = defineProps<{
  area: DeliveryArea
  /** The customer's position, when known. */
  customer?: GeoLocation | null
}>()

const AREA_CLASSES = 'stroke-primary fill-primary'
const ZONE_CLASSES = 'stroke-chart-2 fill-chart-2'
const DOT = 'block size-4 rounded-full border-2 border-background shadow-md'

const mapElement = ref<HTMLDivElement | null>(null)
let map: L.Map | null = null
let layers: L.LayerGroup | null = null

const mergedZones = computed(() => preferredAreas(props.area.zones))
const hasZones = computed(() => mergedZones.value.length > 0)

function dot(classes: string): L.DivIcon {
  return L.divIcon({ className: '', html: `<span class="${DOT} ${classes}"></span>`, iconSize: [16, 16], iconAnchor: [8, 8] })
}

/** Draws the circle and the pins from scratch, then frames them. Cheap: three layers at most. */
function draw(): void {
  if (!map) return
  layers?.remove()
  layers = L.layerGroup().addTo(map)
  const { origin, radiusKm } = props.area

  const range = L.circle([origin.lat, origin.lng], {
    radius: radiusKm * 1000,
    weight: 2,
    fillOpacity: 0.2,
    interactive: false,
  }).addTo(layers)
  range.getElement()?.classList.add(...AREA_CLASSES.split(' '))
  // Not range.getBounds(): a circle measures itself through the map's projection, which does not
  // exist until the map has a view, and this very call is what gives it one. toBounds takes the
  // side of the square in metres, i.e. the diameter.
  const bounds = L.latLng(origin.lat, origin.lng).toBounds(radiusKm * 2000)

  // Drawn after the circle, so its tint does not wash them out.
  for (const preferred of mergedZones.value) {
    const polygon = L.polygon(
      preferred.rings.map((ring) => ring.map((p) => [p.lat, p.lng] as L.LatLngTuple)),
      { weight: 3, dashArray: '6 5', fillOpacity: 0.35 },
    )
      .bindTooltip(`Preferred zone: ${preferred.zoneNames.join(', ')}`, { sticky: true })
      .addTo(layers)
    polygon.getElement()?.classList.add(...ZONE_CLASSES.split(' '))
    bounds.extend(polygon.getBounds())
  }

  // Not keyboard-focusable: the dialog states in words what the pins show.
  L.marker([origin.lat, origin.lng], { icon: dot('bg-foreground'), keyboard: false })
    .bindTooltip('Restaurant')
    .addTo(layers)
  if (props.customer) {
    L.marker([props.customer.lat, props.customer.lng], { icon: dot('bg-info'), keyboard: false })
      .bindTooltip('You')
      .addTo(layers)
    bounds.extend([props.customer.lat, props.customer.lng])
  }
  map.fitBounds(bounds, { padding: [24, 24], maxZoom: 16 })
}

onMounted(() => {
  if (!mapElement.value) return
  map = L.map(mapElement.value, { scrollWheelZoom: false })
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; OpenStreetMap contributors',
  }).addTo(map)
  draw()
})

watch(() => [props.area, props.customer], draw, { deep: true })

// Leaflet measures its container once; in a dialog that happens while it is still opening, so
// the size is corrected and the view framed again whenever the container changes.
useResizeObserver(mapElement, () => {
  if (!map) return
  map.invalidateSize()
  draw()
})

onBeforeUnmount(() => {
  map?.remove()
  map = null
  layers = null
})
</script>

<template>
  <!-- `isolate` keeps Leaflet's high z-indexes inside the dialog. The map element has static
       classes only: Leaflet adds its own to it, and a reactive class binding would wipe them. -->
  <div class="relative isolate h-80 w-full overflow-hidden rounded-xl border md:h-96">
    <div ref="mapElement" class="size-full" role="region" aria-label="Map of the restaurant's delivery area"></div>
    <!-- Above Leaflet's panes and controls, clear of the attribution line. Not interactive, so it
         never blocks dragging the map underneath. The dialog states the same facts in words. -->
    <ul
      class="bg-background/90 text-foreground pointer-events-none absolute right-2 bottom-6 z-[1000] flex flex-col gap-1 rounded-md border px-2 py-1.5 text-xs shadow-sm"
      aria-label="Map legend"
    >
      <li class="flex items-center gap-2">
        <span class="border-primary bg-primary/20 size-3 rounded-full border-2" aria-hidden="true"></span>
        Delivery range
      </li>
      <li v-if="hasZones" class="flex items-center gap-2">
        <span class="border-chart-2 bg-chart-2/35 size-3 rounded-sm border-2 border-dashed" aria-hidden="true"></span>
        Preferred zones
      </li>
      <li class="flex items-center gap-2">
        <span class="bg-foreground border-background size-3 rounded-full border-2" aria-hidden="true"></span>
        Restaurant
      </li>
      <li v-if="customer" class="flex items-center gap-2">
        <span class="bg-info border-background size-3 rounded-full border-2" aria-hidden="true"></span>
        You
      </li>
    </ul>
  </div>
</template>
