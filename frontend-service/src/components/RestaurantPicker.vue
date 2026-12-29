<script setup lang="ts">
// Search restaurants by name or address and pick a few. The chosen ones stay on top, whatever is
// searched next.

import { computed, nextTick, ref } from 'vue'
import { CheckIcon, PlusIcon, SearchIcon, XIcon } from '@lucide/vue'

import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { useRestaurantSearch } from '@/composables/useRestaurantSearch'
import { cn } from '@/lib/utils'

export interface PickedRestaurant {
  id: string
  name: string
}

const props = defineProps<{ max: number }>()
const picked = defineModel<PickedRestaurant[]>({ required: true })

const { query, results, searching, failed, search } = useRestaurantSearch()
const searchBox = ref<InstanceType<typeof Input> | null>(null)
const full = computed(() => picked.value.length >= props.max)

function isPicked(id: string): boolean {
  return picked.value.some((restaurant) => restaurant.id === id)
}

function toggle({ id, name }: PickedRestaurant): void {
  if (isPicked(id)) picked.value = picked.value.filter((restaurant) => restaurant.id !== id)
  else if (!full.value) picked.value = [...picked.value, { id, name }]
}

async function removeChosen(restaurant: PickedRestaurant): Promise<void> {
  toggle(restaurant)
  // The button that had the focus is gone.
  await nextTick()
  searchBox.value?.$el.focus()
}
</script>

<template>
  <div class="flex flex-col gap-3">
    <ul v-if="picked.length" class="flex flex-wrap gap-2" aria-label="Chosen restaurants">
      <li v-for="restaurant in picked" :key="restaurant.id" class="max-w-full">
        <Button
          type="button"
          size="sm"
          class="max-w-full"
          :aria-label="`Remove ${restaurant.name}`"
          @click="removeChosen(restaurant)"
        >
          <span class="truncate">{{ restaurant.name }}</span>
          <XIcon data-icon="inline-end" />
        </Button>
      </li>
    </ul>

    <div class="relative">
      <SearchIcon
        class="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
        aria-hidden="true"
      />
      <!-- Enter would send the form this is part of. -->
      <Input
        ref="searchBox"
        v-model="query"
        type="search"
        class="h-10 pl-9"
        placeholder="Name or address"
        aria-label="Search restaurants by name or address"
        autocomplete="off"
        maxlength="100"
        @keydown.enter.prevent
      />
    </div>

    <p class="flex items-center gap-2 text-sm text-muted-foreground" role="status">
      <Spinner v-if="searching" class="size-3.5" />
      <template v-if="failed">The restaurants could not be loaded.</template>
      <template v-else-if="!searching && results.length === 0">No restaurant found.</template>
      <template v-else>{{ picked.length }} of {{ max }} chosen{{ full ? ': remove one to choose another' : '' }}</template>
    </p>
    <Button v-if="failed" type="button" variant="outline" size="sm" class="self-start" @click="search">Try again</Button>

    <ul
      v-if="results.length"
      :class="cn('flex max-h-64 flex-col gap-1 overflow-y-auto rounded-lg border p-1', searching && 'opacity-60')"
      aria-label="Restaurants found"
    >
      <li v-for="restaurant in results" :key="restaurant.id">
        <button
          type="button"
          :aria-pressed="isPicked(restaurant.id)"
          :disabled="full && !isPicked(restaurant.id)"
          :class="
            cn(
              'flex w-full items-center gap-3 rounded-md px-3 py-2 text-left text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50',
              isPicked(restaurant.id) ? 'bg-accent text-accent-foreground' : 'enabled:hover:bg-muted',
            )
          "
          @click="toggle(restaurant)"
        >
          <span class="min-w-0 flex-1">
            <span class="block truncate font-medium">{{ restaurant.name }}</span>
            <span class="block truncate text-xs opacity-80">{{ restaurant.address }}</span>
          </span>
          <CheckIcon v-if="isPicked(restaurant.id)" class="size-4 shrink-0" aria-hidden="true" />
          <PlusIcon v-else class="size-4 shrink-0 text-muted-foreground" aria-hidden="true" />
        </button>
      </li>
    </ul>
  </div>
</template>
