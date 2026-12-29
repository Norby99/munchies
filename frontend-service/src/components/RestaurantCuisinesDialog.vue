<script setup lang="ts">
// What one restaurant cooks, chosen from a fixed list. Customers see the cuisines on the restaurant's
// card and can search by them; a restaurant with none is left out of those searches.
//
// The choice is saved as a whole (PUT replaces it). The list the page already holds carries the
// cuisines, so nothing is loaded here; saving goes through the store, to keep that list in step.

import { computed, ref, watch } from 'vue'
import { CircleAlertIcon } from '@lucide/vue'

import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Spinner } from '@/components/ui/spinner'
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'
import { ApiError } from '@/api/client'
import { CUISINES, MAX_CUISINES, cuisineLabel } from '@/lib/cuisines'
import type { Cuisine } from '@/lib/cuisines'
import { useRestaurantsStore } from '@/stores/restaurants'
import type { Restaurant } from '@/types'

const props = defineProps<{ restaurant: Restaurant | null }>()
const emit = defineEmits<{ close: [] }>()

const restaurants = useRestaurantsStore()

const chosen = ref<Cuisine[]>([])
const saving = ref(false)
const error = ref<string | null>(null)
const full = computed(() => chosen.value.length >= MAX_CUISINES)

watch(
  () => props.restaurant,
  (restaurant) => {
    if (!restaurant) return
    error.value = null
    chosen.value = [...restaurant.cuisines]
  },
  { immediate: true },
)

async function save(): Promise<void> {
  if (!props.restaurant || saving.value) return
  error.value = null
  saving.value = true
  try {
    await restaurants.updateCuisines(props.restaurant.id, chosen.value)
    emit('close')
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : 'The cuisines could not be saved.'
  } finally {
    saving.value = false
  }
}

function onOpenChange(open: boolean): void {
  if (!open) emit('close')
}
</script>

<template>
  <Dialog :open="restaurant !== null" @update:open="onOpenChange">
    <DialogContent class="max-h-[90dvh] overflow-y-auto sm:max-w-md">
      <form class="contents" @submit.prevent="save">
        <DialogHeader>
          <DialogTitle>Cuisines at {{ restaurant?.name }}</DialogTitle>
          <DialogDescription>
            Customers can search by cuisine: choose up to {{ MAX_CUISINES }} that describe what you serve. With none, the
            restaurant does not appear in those searches.
          </DialogDescription>
        </DialogHeader>

        <ToggleGroup v-model="chosen" type="multiple" variant="outline" :spacing="2" class="w-full flex-wrap" aria-label="Cuisines">
          <ToggleGroupItem
            v-for="cuisine in CUISINES"
            :key="cuisine"
            :value="cuisine"
            :disabled="full && !chosen.includes(cuisine)"
            class="data-[state=on]:border-primary data-[state=on]:bg-primary data-[state=on]:text-primary-foreground"
          >
            {{ cuisineLabel(cuisine) }}
          </ToggleGroupItem>
        </ToggleGroup>
        <p class="text-sm text-muted-foreground tabular-nums" role="status">
          {{ chosen.length }} of {{ MAX_CUISINES }} chosen<template v-if="full">: remove one to choose another</template>
        </p>

        <Alert v-if="error" variant="destructive" role="alert">
          <CircleAlertIcon />
          <AlertDescription>{{ error }}</AlertDescription>
        </Alert>

        <DialogFooter>
          <Button type="button" variant="outline" @click="emit('close')">Cancel</Button>
          <Button type="submit" :disabled="saving">
            <Spinner v-if="saving" data-icon="inline-start" />
            Save cuisines
          </Button>
        </DialogFooter>
      </form>
    </DialogContent>
  </Dialog>
</template>
