<script setup lang="ts">
// What the assistant proposes from one restaurant: dishes with their menu prices, the model's reason
// for each, and the total.

import { StoreIcon } from '@lucide/vue'

import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Separator } from '@/components/ui/separator'
import type { ProposedOrder } from '@/api/proposals'
import { formatCents } from '@/utils/money'

defineProps<{ order: ProposedOrder }>()
</script>

<template>
  <Card>
    <CardHeader>
      <CardTitle class="text-lg font-bold">
        <h3 class="flex items-center gap-2">
          <StoreIcon class="size-5 shrink-0 text-muted-foreground" aria-hidden="true" />
          <RouterLink
            :to="{ name: 'restaurant-detail', params: { restaurantId: order.restaurantId } }"
            class="min-w-0 break-words underline-offset-4 outline-none hover:underline focus-visible:underline"
          >
            {{ order.restaurantName }}
          </RouterLink>
        </h3>
      </CardTitle>
    </CardHeader>
    <CardContent class="flex flex-col gap-4">
      <ul class="flex flex-col gap-3">
        <li v-for="line in order.lines" :key="line.itemId" class="flex gap-3 text-sm">
          <span class="font-semibold tabular-nums">{{ line.quantity }}&times;</span>
          <div class="min-w-0 flex-1">
            <p class="font-medium break-words">{{ line.name }}</p>
            <p class="text-pretty break-words text-muted-foreground">{{ line.reason }}</p>
          </div>
          <span class="tabular-nums">{{ formatCents(line.unitPriceCents * line.quantity) }}</span>
        </li>
      </ul>
      <Separator />
      <p class="flex items-baseline justify-between text-sm font-semibold">
        <span>Total for this restaurant</span>
        <span class="tabular-nums">{{ formatCents(order.totalCents) }}</span>
      </p>
    </CardContent>
  </Card>
</template>
