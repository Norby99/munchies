<script setup lang="ts">
// How and when to receive the order of one restaurant of a proposal: delivery or takeaway with a
// time, or not now. Only times with room for all of its dishes are offered.

import { computed, toRef, watch } from 'vue'
import { BikeIcon, ClockIcon, StoreIcon } from '@lucide/vue'

import ChoiceCard from '@/components/ChoiceCard.vue'
import TimeSlotPicker from '@/components/TimeSlotPicker.vue'
import { FieldGroup, FieldLegend, FieldSet } from '@/components/ui/field'
import { RadioGroup } from '@/components/ui/radio-group'
import type { ProposedOrder } from '@/api/proposals'
import type { GeoPoint } from '@/api/schedule'
import type { OrderChoice } from '@/composables/useProposalConfirmation'
import { useTimeSlots } from '@/composables/useTimeSlots'

const props = defineProps<{
  order: ProposedOrder
  /** Where to deliver, once known. */
  position: GeoPoint | null
  /** Offers "not now", for a proposal with other orders to place. */
  canWait: boolean
  error?: string
}>()
const choice = defineModel<OrderChoice>({ required: true })
defineSlots<{ 'needs-position'?: () => unknown }>()

const dishes = computed(() => props.order.lines.reduce((sum, line) => sum + line.quantity, 0))
const needsPosition = computed(() => choice.value.receiveAs === 'DELIVERY' && !props.position)

const { times, refresh } = useTimeSlots(() => {
  const { receiveAs, date } = choice.value
  if (receiveAs === 'LATER' || needsPosition.value) return null
  const location = receiveAs === 'DELIVERY' ? (props.position ?? undefined) : undefined
  return { restaurantId: props.order.restaurantId, date, orderType: receiveAs, location, dishes: dishes.value }
}, toRef(choice.value, 'slot'))

// A refusal often means that the time was just taken: show what is left.
watch(
  () => props.order,
  (order) => {
    if (order.status === 'REFUSED') refresh()
  },
)
</script>

<template>
  <FieldGroup>
    <FieldSet>
      <FieldLegend variant="label">
        How do you want it?<span class="sr-only"> ({{ order.restaurantName }})</span>
      </FieldLegend>
      <RadioGroup v-model="choice.receiveAs" :class="['grid gap-3', canWait ? 'sm:grid-cols-3' : 'sm:grid-cols-2']">
        <ChoiceCard :id="`receive-delivery-${order.restaurantId}`" value="DELIVERY" title="Delivery" description="To your door" :icon="BikeIcon" />
        <ChoiceCard :id="`receive-takeaway-${order.restaurantId}`" value="TAKEAWAY" title="Takeaway" description="You pick it up" :icon="StoreIcon" />
        <ChoiceCard
          v-if="canWait"
          :id="`receive-later-${order.restaurantId}`"
          value="LATER"
          title="Not now"
          description="Leave it out"
          :icon="ClockIcon"
        />
      </RadioGroup>
    </FieldSet>
    <TimeSlotPicker
      v-if="choice.receiveAs !== 'LATER'"
      v-model:date="choice.date"
      v-model:slot="choice.slot"
      :times="times"
      :order-type="choice.receiveAs"
      :needs-position="needsPosition"
      :error="error"
    >
      <template #needs-position><slot name="needs-position" /></template>
    </TimeSlotPicker>
  </FieldGroup>
</template>
