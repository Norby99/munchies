<script setup lang="ts">
// What the customer asks the assistant: free text, where to look, and an optional budget. The text does
// not choose the restaurants, so the customer does: by cuisine, by the area around them or both, or one
// by one. The service takes either a search or a list of restaurants, so only the open tab is sent.
//
// The draft belongs to the page, which keeps it while a proposal is shown: "ask again" then starts
// from the same words. The position is asked for on click and rounded to about 100 m.

import { computed, reactive } from 'vue'
import { LocateFixedIcon, SparklesIcon } from '@lucide/vue'

import CuisineMenu from '@/components/CuisineMenu.vue'
import RestaurantPicker from '@/components/RestaurantPicker.vue'
import type { PickedRestaurant } from '@/components/RestaurantPicker.vue'
import { Button } from '@/components/ui/button'
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel, FieldLegend, FieldSet } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { Toggle } from '@/components/ui/toggle'
import { MAX_REQUEST_LENGTH, MAX_RESTAURANTS, type ProposalRequest } from '@/api/proposals'
import { NEAR_RADIUS_KM } from '@/api/restaurants'
import type { NearFilter } from '@/api/restaurants'
import { AREA_DECIMALS, useGeolocation } from '@/composables/useGeolocation'
import { cuisineLabel } from '@/lib/cuisines'
import type { Cuisine } from '@/lib/cuisines'
import { parseEuroCents } from '@/utils/money'

export interface ProposalDraft {
  request: string
  /** The open tab. */
  by: 'AREA' | 'RESTAURANTS'
  cuisines: Cuisine[]
  near: NearFilter | null
  restaurants: PickedRestaurant[]
  /** As typed. */
  budget: string
}

defineProps<{ asking: boolean; disabled: boolean }>()
const draft = defineModel<ProposalDraft>({ required: true })
const emit = defineEmits<{ ask: [request: ProposalRequest] }>()

const { locating, locate } = useGeolocation()
const errors = reactive<{ request?: string; where?: string; budget?: string }>({})

const where = computed(() => {
  const { cuisines, near } = draft.value
  const serving = cuisines.length ? ` serving ${cuisines.map(cuisineLabel).join(' or ')}` : ''
  const within = near ? ` within ${near.radiusKm} km of you` : ''
  return serving || within ? `Restaurants${serving}${within}.` : 'Pick cuisines, "Near me", or both.'
})

function setCuisines(cuisines: Cuisine[]): void {
  draft.value.cuisines = cuisines
  errors.where = undefined
}

async function toggleNear(): Promise<void> {
  errors.where = undefined
  if (draft.value.near) {
    draft.value.near = null
    return
  }
  const found = await locate(AREA_DECIMALS)
  if (found === 'unsupported') {
    errors.where = 'This browser cannot share your position: pick cuisines instead.'
  } else if (found === 'unreadable') {
    errors.where = 'Your position could not be read: allow it in the browser, or pick cuisines.'
  } else {
    draft.value.near = { ...found, radiusKm: NEAR_RADIUS_KM }
  }
}

function submit(): void {
  const { by, budget } = draft.value
  const byArea = by === 'AREA'
  const cuisines = byArea ? draft.value.cuisines : []
  const near = byArea ? draft.value.near : null
  const restaurantIds = byArea ? [] : draft.value.restaurants.map((restaurant) => restaurant.id)
  const request = draft.value.request.trim()
  const budgetCents = budget.trim() ? parseEuroCents(budget) : null
  errors.request = request ? undefined : 'Say what you would like to eat.'
  if (cuisines.length || near || restaurantIds.length) errors.where = undefined
  else errors.where = byArea ? 'Pick at least one cuisine, or "Near me".' : 'Pick at least one restaurant.'
  errors.budget = budget.trim() && !budgetCents ? 'Enter an amount in euro, like 25 or 25,50.' : undefined
  if (errors.request || errors.where || errors.budget) return
  emit('ask', { request, restaurantIds, cuisines, near, budgetCents })
}
</script>

<template>
  <form novalidate @submit.prevent="submit">
    <FieldGroup>
      <Field :data-invalid="!!errors.request || undefined">
        <FieldLabel for="assistant-request">What would you like?</FieldLabel>
        <Textarea
          id="assistant-request"
          v-model="draft.request"
          rows="3"
          :maxlength="MAX_REQUEST_LENGTH"
          placeholder="Pizza for three and some sushi, nothing spicy"
          required
          :aria-invalid="!!errors.request || undefined"
          :aria-describedby="errors.request ? 'assistant-request-error' : undefined"
        />
        <FieldError v-if="errors.request" id="assistant-request-error">{{ errors.request }}</FieldError>
      </Field>

      <!-- min-w-0: a fieldset is otherwise as wide as the longest restaurant name in it. -->
      <FieldSet
        class="min-w-0"
        :data-invalid="!!errors.where || undefined"
        :aria-describedby="errors.where ? 'assistant-where assistant-where-error' : 'assistant-where'"
      >
        <FieldLegend variant="label">Where should it look?</FieldLegend>
        <Tabs v-model="draft.by" @update:model-value="errors.where = undefined">
          <TabsList class="mb-2 h-10!">
            <TabsTrigger value="AREA" class="px-3">Cuisine or nearby</TabsTrigger>
            <TabsTrigger value="RESTAURANTS" class="px-3">My choice</TabsTrigger>
          </TabsList>
          <TabsContent value="AREA" class="flex flex-col gap-3">
            <FieldDescription id="assistant-where">{{ where }}</FieldDescription>
            <div class="flex flex-wrap gap-2">
              <CuisineMenu :model-value="draft.cuisines" @update:model-value="setCuisines" />
              <Toggle
                variant="outline"
                class="h-11 px-3 data-[state=on]:border-primary data-[state=on]:bg-primary data-[state=on]:text-primary-foreground"
                :model-value="draft.near !== null"
                :disabled="locating"
                @update:model-value="toggleNear"
              >
                <Spinner v-if="locating" data-icon="inline-start" />
                <LocateFixedIcon v-else data-icon="inline-start" />
                Near me
              </Toggle>
            </div>
          </TabsContent>
          <TabsContent value="RESTAURANTS" class="flex min-w-0 flex-col gap-3">
            <FieldDescription id="assistant-where">Pick up to {{ MAX_RESTAURANTS }} restaurants.</FieldDescription>
            <RestaurantPicker
              v-model="draft.restaurants"
              :max="MAX_RESTAURANTS"
              @update:model-value="errors.where = undefined"
            />
          </TabsContent>
        </Tabs>
        <FieldError v-if="errors.where" id="assistant-where-error">{{ errors.where }}</FieldError>
      </FieldSet>

      <Field :data-invalid="!!errors.budget || undefined">
        <FieldLabel for="assistant-budget">Budget in euro (optional)</FieldLabel>
        <Input
          id="assistant-budget"
          v-model="draft.budget"
          class="h-10 sm:max-w-40"
          inputmode="decimal"
          autocomplete="off"
          placeholder="40"
          :aria-invalid="!!errors.budget || undefined"
          :aria-describedby="errors.budget ? 'assistant-budget-error' : undefined"
        />
        <FieldError v-if="errors.budget" id="assistant-budget-error">{{ errors.budget }}</FieldError>
      </Field>

      <Button type="submit" size="lg" class="h-11 sm:self-start" :disabled="asking || locating || disabled">
        <Spinner v-if="asking" data-icon="inline-start" />
        <SparklesIcon v-else data-icon="inline-start" />
        Propose an order
      </Button>
    </FieldGroup>
  </form>
</template>
