<script setup lang="ts">
// The cuisines of a restaurant as badges, in the order its manager chose; nothing when it has none.

import { Badge } from '@/components/ui/badge'
import { cuisineLabel } from '@/lib/cuisines'
import type { Cuisine } from '@/lib/cuisines'

defineProps<{ cuisines: Cuisine[] }>()
</script>

<template>
  <ul v-if="cuisines.length" class="flex flex-wrap gap-1.5" aria-label="Cuisines">
    <li v-for="cuisine in cuisines" :key="cuisine">
      <Badge variant="outline">{{ cuisineLabel(cuisine) }}</Badge>
    </li>
  </ul>
</template>
