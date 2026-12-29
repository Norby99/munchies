<script setup lang="ts">
// Drop-down to choose any number of cuisines, none meaning any. It stays open while choosing. The
// button shows how many are chosen.

import { ChevronDownIcon, UtensilsIcon, XIcon } from '@lucide/vue'

import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuCheckboxItem,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { CUISINES, cuisineLabel } from '@/lib/cuisines'
import type { Cuisine } from '@/lib/cuisines'

const chosen = defineModel<Cuisine[]>({ required: true })

function toggle(cuisine: Cuisine): void {
  chosen.value = chosen.value.includes(cuisine)
    ? chosen.value.filter((c) => c !== cuisine)
    : [...chosen.value, cuisine]
}
</script>

<template>
  <DropdownMenu>
    <DropdownMenuTrigger as-child>
      <Button type="button" :variant="chosen.length ? 'default' : 'outline'" class="h-11 px-3">
        <UtensilsIcon data-icon="inline-start" />
        Cuisine<template v-if="chosen.length"> ({{ chosen.length }})</template>
        <ChevronDownIcon data-icon="inline-end" />
      </Button>
    </DropdownMenuTrigger>
    <DropdownMenuContent align="end" class="max-h-80 w-48">
      <!-- .prevent keeps the menu open, to choose several. -->
      <DropdownMenuCheckboxItem
        v-for="cuisine in CUISINES"
        :key="cuisine"
        :model-value="chosen.includes(cuisine)"
        @update:model-value="toggle(cuisine)"
        @select.prevent
      >
        {{ cuisineLabel(cuisine) }}
      </DropdownMenuCheckboxItem>
      <template v-if="chosen.length">
        <DropdownMenuSeparator />
        <DropdownMenuItem @select="chosen = []"><XIcon /> Any cuisine</DropdownMenuItem>
      </template>
    </DropdownMenuContent>
  </DropdownMenu>
</template>
