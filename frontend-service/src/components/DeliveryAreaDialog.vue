<script setup lang="ts">
// Dialog showing a customer where a restaurant delivers (DeliveryAreaMap), opened from the
// restaurant page and from the checkout. Presentational: the caller loads the area
// (useDeliveryArea) and owns the open state.

import { computed } from 'vue'

import DeliveryAreaMap from '@/components/DeliveryAreaMap.vue'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import type { GeoLocation } from '@/api/restaurants'
import type { DeliveryArea } from '@/composables/useDeliveryArea'

const props = defineProps<{
  open: boolean
  restaurantName: string
  area: DeliveryArea
  customer?: GeoLocation | null
}>()

const emit = defineEmits<{ 'update:open': [open: boolean] }>()

// The same facts as the map, in words, so the dialog does not rely on the picture alone.
const description = computed(() => {
  const parts = [`${props.restaurantName} delivers within about ${formatKm(props.area.radiusKm)} of the restaurant.`]
  if (props.area.zones.length > 0) {
    parts.push('The dashed areas are its preferred zones: orders there can share a trip with others nearby.')
  }
  if (props.customer) parts.push('The blue dot is the position you shared.')
  return parts.join(' ')
})

function formatKm(km: number): string {
  return `${Number.isInteger(km) ? km : km.toFixed(1)} km`
}
</script>

<template>
  <Dialog :open="open" @update:open="emit('update:open', $event)">
    <DialogContent class="sm:max-w-2xl">
      <DialogHeader>
        <DialogTitle>Delivery area</DialogTitle>
        <DialogDescription>{{ description }}</DialogDescription>
      </DialogHeader>
      <DeliveryAreaMap :area="area" :customer="customer" />
      <DialogFooter>
        <Button variant="outline" @click="emit('update:open', false)">Close</Button>
      </DialogFooter>
    </DialogContent>
  </Dialog>
</template>
