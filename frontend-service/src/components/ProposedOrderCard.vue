<script setup lang="ts">
// What the assistant proposes from one restaurant: dishes with their menu prices, the model's reason
// for each, the total, and what became of the order once it was sent. An order that may exist is never
// offered again. The default slot is for choosing how to receive it.

import { CircleAlertIcon, CircleCheckIcon, CircleHelpIcon, StoreIcon } from '@lucide/vue'

import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Separator } from '@/components/ui/separator'
import { Spinner } from '@/components/ui/spinner'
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

      <Alert v-if="order.status === 'PLACED'">
        <CircleCheckIcon class="text-success!" />
        <AlertTitle>Order placed</AlertTitle>
        <AlertDescription class="flex flex-col items-start">
          <p v-if="order.placedTotalCents !== null && order.placedTotalCents !== order.totalCents">
            The menu changed in the meantime: it costs {{ formatCents(order.placedTotalCents) }} instead of
            {{ formatCents(order.totalCents) }}. You can cancel it until you pay.
          </p>
          <p v-else>Not paid yet.</p>
          <Button v-if="order.orderId" as-child size="sm" class="no-underline!">
            <RouterLink :to="{ name: 'order-detail', params: { orderId: order.orderId } }">
              View and pay<span class="sr-only"> ({{ order.restaurantName }})</span>
            </RouterLink>
          </Button>
        </AlertDescription>
      </Alert>
      <Alert v-else-if="order.status === 'PLACING'">
        <Spinner />
        <AlertTitle>Being sent to the restaurant</AlertTitle>
      </Alert>
      <Alert v-else-if="order.status === 'UNKNOWN'">
        <CircleHelpIcon class="text-warning!" />
        <AlertTitle>This order may have been placed</AlertTitle>
        <AlertDescription class="flex flex-col items-start">
          <p>No clear answer came back. Look for it in "My orders" before ordering it again.</p>
          <Button as-child size="sm" variant="outline" class="no-underline!">
            <RouterLink :to="{ name: 'my-orders' }">My orders</RouterLink>
          </Button>
        </AlertDescription>
      </Alert>
      <Alert v-else-if="order.status === 'REFUSED'" variant="destructive">
        <CircleAlertIcon />
        <AlertTitle>This order was not placed</AlertTitle>
        <AlertDescription v-if="order.failure">{{ order.failure }}</AlertDescription>
      </Alert>

      <slot />
    </CardContent>
  </Card>
</template>
