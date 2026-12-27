<script setup lang="ts">
// Day and time of an order, among the slots the kitchen (and, for a delivery, a driver) can still take:
// see useTimeSlots. When there are none, it says why, and what the customer can do about it.

import { computed } from 'vue'
import { BikeIcon, CalendarXIcon, CircleAlertIcon, MapPinOffIcon } from '@lucide/vue'

import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { FieldError, FieldLegend, FieldSet } from '@/components/ui/field'
import { Spinner } from '@/components/ui/spinner'
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'
import { bookableDays } from '@/composables/useTimeSlots'
import type { TimeSlots } from '@/composables/useTimeSlots'

// Shared look of a selected day/slot toggle.
const TOGGLE_ON = 'data-[state=on]:border-primary data-[state=on]:bg-primary data-[state=on]:text-primary-foreground'

const props = defineProps<{
  times: TimeSlots
  orderType: 'DELIVERY' | 'TAKEAWAY'
  /** A delivery whose address is not known yet. */
  needsPosition: boolean
  /** Shown under the times, e.g. when none was chosen. */
  error?: string
}>()
/** "YYYY-MM-DD". */
const date = defineModel<string>('date', { required: true })
/** Start of the slot, in epoch ms as a string; '' = none. */
const slot = defineModel<string>('slot', { required: true })
defineSlots<{
  /** What to offer when the address is out of the delivery range, e.g. a map of it. */
  'out-of-range'?: () => unknown
  /** How to share the position, when it is not asked for above the times. */
  'needs-position'?: () => unknown
}>()

const days = bookableDays()
const legend = computed(() => (props.orderType === 'DELIVERY' ? 'Delivery time' : 'Pickup time'))

// Clicking the chosen day would unselect it, but there is always a day: the times depend on it.
function chooseDay(day: unknown): void {
  if (typeof day === 'string' && day) date.value = day
}
</script>

<template>
  <FieldSet>
    <FieldLegend variant="label">Day</FieldLegend>
    <ToggleGroup
      :model-value="date"
      type="single"
      variant="outline"
      :spacing="2"
      class="flex-wrap"
      aria-label="Day"
      @update:model-value="chooseDay"
    >
      <ToggleGroupItem v-for="day in days" :key="day.value" :value="day.value" :class="['h-9 px-3', TOGGLE_ON]">
        {{ day.label }}
      </ToggleGroupItem>
    </ToggleGroup>
  </FieldSet>

  <FieldSet :data-invalid="!!error || undefined">
    <FieldLegend variant="label">{{ legend }}</FieldLegend>
    <div v-if="times.loading" class="flex items-center gap-2 py-2 text-sm text-muted-foreground" role="status">
      <Spinner /> Looking for available times...
    </div>
    <slot v-else-if="needsPosition" name="needs-position">
      <p class="text-sm text-muted-foreground">Share your position above to see the delivery times.</p>
    </slot>
    <Alert v-else-if="times.error" variant="destructive">
      <CircleAlertIcon />
      <AlertDescription>{{ times.error }}</AlertDescription>
    </Alert>
    <Alert v-else-if="!times.offered">
      <BikeIcon />
      <AlertTitle>This restaurant does not deliver yet</AlertTitle>
      <AlertDescription>You can still order for takeaway.</AlertDescription>
    </Alert>
    <Alert v-else-if="times.unavailable" role="status">
      <MapPinOffIcon />
      <AlertTitle>This address is outside the restaurant's delivery range</AlertTitle>
      <AlertDescription class="flex flex-col items-start gap-3">
        <p>No day will work for this position. You can still order for takeaway.</p>
        <slot name="out-of-range" />
      </AlertDescription>
    </Alert>
    <p v-else-if="times.slots.length === 0" class="flex items-center gap-2 text-sm text-muted-foreground">
      <CalendarXIcon class="size-4" aria-hidden="true" />
      {{
        times.tooSmall
          ? 'No time on this day has room for all these dishes: try another one.'
          : 'No times left on this day: try another one.'
      }}
    </p>
    <ToggleGroup
      v-else
      v-model="slot"
      type="single"
      variant="outline"
      :spacing="2"
      class="flex-wrap"
      :aria-label="legend"
    >
      <ToggleGroupItem
        v-for="option in times.slots"
        :key="option.startEpochMs"
        :value="String(option.startEpochMs)"
        :class="['h-9 px-3 tabular-nums', TOGGLE_ON]"
      >
        {{ option.start }}
      </ToggleGroupItem>
    </ToggleGroup>
    <FieldError v-if="error">{{ error }}</FieldError>
  </FieldSet>
</template>
