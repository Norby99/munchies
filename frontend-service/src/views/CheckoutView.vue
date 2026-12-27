<script setup lang="ts">
// Customer checkout: pick how to receive the order, the day and a time slot, fill the per-type
// details, review the bag, then book it through scheduler-service (POST /schedule/{id}/orders),
// which places the order in order-service once the kitchen (and, for delivery, a driver trip) can
// take it.
//
// DINE_IN ("At my table") is offered only to a customer with an active table reservation at this
// restaurant (booked and not yet ended): the order goes straight to order-service with the
// reservation id, and order-service takes the table and the guests from the reservation. It needs
// no time slot, since the customer is (or will be) seated.
//
// Slots come from GET /schedule/{id}/availability for the chosen day and type. Delivery slots also
// depend on where the customer is (a trip must be able to reach them), so the customer's position
// is asked for before delivery slots are shown; a restaurant that has not set its location and
// capacity policy offers no delivery at all. When the address is beyond the restaurant's delivery
// range the scheduler says so, and the page explains it and shows the range on a map instead of
// suggesting another day.
//
// On success the cart is emptied and the user lands on the order page, where they can pay.

import { computed, onMounted, reactive, ref, toRef } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowLeftIcon,
  BikeIcon,
  CircleAlertIcon,
  LocateFixedIcon,
  MapIcon,
  ShoppingBagIcon,
  StoreIcon,
  UtensilsIcon,
} from '@lucide/vue'

import ChoiceCard from '@/components/ChoiceCard.vue'
import DeliveryAreaDialog from '@/components/DeliveryAreaDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import StateBlock from '@/components/StateBlock.vue'
import TimeSlotPicker from '@/components/TimeSlotPicker.vue'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel, FieldLegend, FieldSet } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { RadioGroup } from '@/components/ui/radio-group'
import { Separator } from '@/components/ui/separator'
import { Spinner } from '@/components/ui/spinner'
import { ApiError } from '@/api/client'
import * as ordersApi from '@/api/orders'
import * as reservationsApi from '@/api/reservations'
import * as scheduleApi from '@/api/schedule'
import type { GeoPoint } from '@/api/schedule'
import { useDeliveryArea } from '@/composables/useDeliveryArea'
import { useGeolocation } from '@/composables/useGeolocation'
import { useOnline } from '@/composables/useOnline'
import { useRestaurantCatalog } from '@/composables/useRestaurantCatalog'
import { useTimeSlots } from '@/composables/useTimeSlots'
import { useCartStore } from '@/stores/cart'
import { useSessionStore } from '@/stores/session'
import { formatDay, formatTimeRange, isActive } from '@/utils/reservations'
import { toDateInput } from '@/utils/time'
import type { LoadStatus, Reservation } from '@/types'

const props = defineProps<{ restaurantId: string }>()

type CheckoutType = 'DELIVERY' | 'TAKEAWAY' | 'DINE_IN'

const router = useRouter()
const cart = useCartStore()
const session = useSessionStore()
const { isOnline } = useOnline()
const catalog = useRestaurantCatalog()

const status = ref<LoadStatus>('loading')
const submitting = ref(false)
const formError = ref<string | null>(null)

const form = reactive({
  orderType: 'DELIVERY' as CheckoutType,
  date: toDateInput(new Date()),
  // Epoch ms of the chosen slot start, as a string (ToggleGroup values are strings); '' = none.
  slot: '',
  // DINE_IN: the reservation the order is for.
  reservationId: '',
  deliveryAddress: '',
  bellName: '',
  customerPhone: '',
  customerName: session.user?.username ?? '',
  // Kept as strings: an empty field must stay empty, not become 0.
  lat: '',
  lng: '',
})
const fieldErrors = reactive<Partial<Record<keyof typeof form, string>>>({})

const { area: deliveryArea } = useDeliveryArea(() => props.restaurantId)
const deliveryAreaOpen = ref(false)
const { locating, locate } = useGeolocation()
// The customer's active reservations at this restaurant, which make "At my table" available.
const tableReservations = ref<Reservation[]>([])
const isDineIn = computed(() => form.orderType === 'DINE_IN')

const lines = computed(() => cart.lines(catalog.mergedMenu.value))
const totalLabel = computed(() => cart.totalLabel(catalog.mergedMenu.value))

// The customer's position, once both coordinates are valid; required for delivery slots.
const position = computed<GeoPoint | null>(() => {
  if (form.lat.trim() === '' || form.lng.trim() === '') return null
  const lat = Number(form.lat)
  const lng = Number(form.lng)
  if (!Number.isFinite(lat) || !Number.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) return null
  return { lat, lng }
})
const needsPosition = computed(() => form.orderType === 'DELIVERY' && position.value === null)

// Nothing to ask while the page loads, for an order at the table, and for a delivery to nowhere yet.
const { times, refresh: refreshSlots } = useTimeSlots(() => {
  const { orderType, date } = form
  if (status.value !== 'ready' || orderType === 'DINE_IN' || needsPosition.value) return null
  const location = orderType === 'DELIVERY' ? (position.value ?? undefined) : undefined
  return { restaurantId: props.restaurantId, date, orderType, location }
}, toRef(form, 'slot'))

async function load(): Promise<void> {
  status.value = 'loading'
  try {
    // The cart belongs to one restaurant: reaching another restaurant's checkout by URL must
    // not submit items that do not belong to it.
    if (cart.restaurantId !== props.restaurantId || cart.isEmpty) {
      status.value = 'empty'
      return
    }
    await Promise.all([catalog.load(props.restaurantId), loadTableReservations()])
    status.value = lines.value.length === 0 ? 'empty' : 'ready'
  } catch {
    status.value = 'error'
  }
}

// Best-effort: without them, checkout simply offers no "At my table".
async function loadTableReservations(): Promise<void> {
  try {
    const list = await reservationsApi.listReservations(props.restaurantId)
    tableReservations.value = list.filter((r) => isActive(r)).sort((a, b) => a.start.localeCompare(b.start))
    if (tableReservations.value.length > 0) {
      form.orderType = 'DINE_IN'
      form.reservationId = tableReservations.value[0].id
    }
  } catch {
    tableReservations.value = []
  }
}

onMounted(load)

async function useCurrentPosition(): Promise<void> {
  delete fieldErrors.lat
  const found = await locate()
  if (found === 'unsupported') {
    fieldErrors.lat = 'This browser cannot share your position: enter the coordinates by hand.'
  } else if (found === 'unreadable') {
    fieldErrors.lat = 'Your position could not be read: enter the coordinates by hand.'
  } else {
    form.lat = found.lat.toFixed(6)
    form.lng = found.lng.toFixed(6)
  }
}

function validate(): boolean {
  for (const key of Object.keys(fieldErrors) as (keyof typeof form)[]) delete fieldErrors[key]

  if (form.orderType === 'DINE_IN') {
    if (!form.reservationId) fieldErrors.reservationId = 'Choose the reservation you are ordering for.'
    return Object.keys(fieldErrors).length === 0
  }

  if (form.orderType === 'DELIVERY') {
    if (!position.value) fieldErrors.lat = 'Share your position or enter valid coordinates.'
    if (!form.deliveryAddress.trim()) fieldErrors.deliveryAddress = 'Enter the delivery address.'
    if (!form.bellName.trim()) fieldErrors.bellName = 'Enter the name on the doorbell.'
    if (!/^\+?[0-9 ]{6,20}$/.test(form.customerPhone.trim())) {
      fieldErrors.customerPhone = 'Enter a valid phone number (digits, optional leading +).'
    }
  } else if (!form.customerName.trim()) {
    fieldErrors.customerName = 'Enter the name to give at pickup.'
  }
  if (!form.slot) fieldErrors.slot = 'Choose a time.'

  return Object.keys(fieldErrors).length === 0
}

async function submit(): Promise<void> {
  formError.value = null
  if (!validate()) {
    formError.value = 'Some fields need your attention.'
    return
  }

  const items = lines.value.map((line) => ({ menuItemId: line.itemId, quantity: line.quantity }))
  const slotStartEpochMs = Number(form.slot)

  submitting.value = true
  try {
    if (form.orderType === 'DINE_IN') {
      const reservation = tableReservations.value.find((r) => r.id === form.reservationId)!
      const order = await ordersApi.placeOrder({
        orderType: 'DINE_IN',
        restaurantId: props.restaurantId,
        items,
        reservationId: reservation.id,
        tableNumber: reservation.tableNumber,
        numberOfGuests: reservation.numberOfGuests,
      })
      cart.clear()
      await router.replace({ name: 'order-detail', params: { orderId: order.orderId } })
      return
    }
    const booked = await scheduleApi.scheduleOrder(
      props.restaurantId,
      form.orderType === 'DELIVERY'
        ? {
            orderType: 'DELIVERY',
            items,
            slotStartEpochMs,
            deliveryAddress: form.deliveryAddress.trim(),
            deliveryLocation: position.value!,
            bellName: form.bellName.trim(),
            customerPhone: form.customerPhone.trim(),
          }
        : { orderType: 'TAKEAWAY', items, slotStartEpochMs, customerName: form.customerName.trim() },
    )
    cart.clear()
    await router.replace({ name: 'order-detail', params: { orderId: booked.orderId } })
  } catch (err) {
    formError.value = err instanceof ApiError ? err.message : 'The order could not be placed.'
    // The slot (or its last delivery trip) may have just been taken: show what is left.
    if (err instanceof ApiError && err.code === 409) await refreshSlots()
  } finally {
    submitting.value = false
  }
}

function backToMenu(): void {
  router.push({ name: 'restaurant-detail', params: { restaurantId: props.restaurantId } })
}
</script>

<template>
  <div class="mx-auto max-w-5xl">
    <Button variant="ghost" class="mb-4 -ml-2.5" @click="backToMenu">
      <ArrowLeftIcon data-icon="inline-start" /> Back to the menu
    </Button>
    <PageHeader eyebrow="Checkout" :title="catalog.restaurant.value?.name ?? 'Your order'" />

    <DeliveryAreaDialog
      v-if="deliveryArea"
      v-model:open="deliveryAreaOpen"
      :restaurant-name="catalog.restaurant.value?.name ?? 'This restaurant'"
      :area="deliveryArea"
      :customer="position"
    />

    <StateBlock
      :status="status"
      empty-title="Your bag is empty"
      empty-body="Add something from this restaurant's menu before checking out."
      :empty-icon="ShoppingBagIcon"
      empty-action-label="Back to the menu"
      @retry="load"
      @empty-action="backToMenu"
    >
      <form class="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_360px]" novalidate @submit.prevent="submit">
        <Card>
          <CardHeader>
            <CardTitle class="text-lg">How do you want it?</CardTitle>
            <CardDescription>
              {{ isDineIn ? 'Order now and it is served at your table.' : 'Pick a time the kitchen can still take.' }}
            </CardDescription>
          </CardHeader>
          <CardContent>
            <FieldGroup>
              <FieldSet>
                <FieldLegend class="sr-only">Order type</FieldLegend>
                <RadioGroup
                  v-model="form.orderType"
                  :class="['grid gap-3', tableReservations.length ? 'sm:grid-cols-3' : 'sm:grid-cols-2']"
                >
                  <ChoiceCard
                    v-if="tableReservations.length"
                    id="checkout-dine-in"
                    value="DINE_IN"
                    title="At my table"
                    description="Served at your reserved table"
                    :icon="UtensilsIcon"
                  />
                  <ChoiceCard id="checkout-delivery" value="DELIVERY" title="Delivery" description="We bring it to your door" :icon="BikeIcon" />
                  <ChoiceCard id="checkout-takeaway" value="TAKEAWAY" title="Takeaway" description="Pick it up yourself" :icon="StoreIcon" />
                </RadioGroup>
              </FieldSet>

              <FieldSet v-if="isDineIn" :data-invalid="!!fieldErrors.reservationId || undefined">
                <FieldLegend variant="label">Your reservation</FieldLegend>
                <FieldDescription>The kitchen serves the order at the table booked for you.</FieldDescription>
                <RadioGroup v-model="form.reservationId" class="grid gap-3">
                  <ChoiceCard
                    v-for="reservation in tableReservations"
                    :id="`checkout-reservation-${reservation.id}`"
                    :key="reservation.id"
                    :value="reservation.id"
                    :title="`Table ${reservation.tableNumber} · ${reservation.numberOfGuests} ${reservation.numberOfGuests === 1 ? 'guest' : 'guests'}`"
                    :description="`${formatDay(reservation.start)}, ${formatTimeRange(reservation)}`"
                  />
                </RadioGroup>
                <FieldError v-if="fieldErrors.reservationId">{{ fieldErrors.reservationId }}</FieldError>
              </FieldSet>

              <template v-if="form.orderType !== 'DINE_IN'">

              <Field v-if="form.orderType === 'DELIVERY'" :data-invalid="!!fieldErrors.lat || undefined">
                <FieldLabel for="checkout-lat">Your position</FieldLabel>
                <FieldDescription>Needed to check that a driver can reach you at the time you pick.</FieldDescription>
                <div class="grid gap-3 sm:grid-cols-[1fr_1fr_auto]">
                  <Input
                    id="checkout-lat"
                    v-model="form.lat"
                    class="h-10"
                    inputmode="decimal"
                    placeholder="Latitude"
                    aria-label="Latitude"
                    :aria-invalid="!!fieldErrors.lat || undefined"
                  />
                  <Input
                    id="checkout-lng"
                    v-model="form.lng"
                    class="h-10"
                    inputmode="decimal"
                    placeholder="Longitude"
                    aria-label="Longitude"
                    :aria-invalid="!!fieldErrors.lat || undefined"
                  />
                  <Button type="button" variant="outline" class="h-10" :disabled="locating" @click="useCurrentPosition">
                    <Spinner v-if="locating" data-icon="inline-start" />
                    <LocateFixedIcon v-else data-icon="inline-start" />
                    Use my position
                  </Button>
                </div>
                <FieldError v-if="fieldErrors.lat">{{ fieldErrors.lat }}</FieldError>
              </Field>

              <TimeSlotPicker
                v-model:date="form.date"
                v-model:slot="form.slot"
                :times="times"
                :order-type="form.orderType"
                :needs-position="needsPosition"
                :error="fieldErrors.slot"
              >
                <template v-if="deliveryArea" #out-of-range>
                  <Button type="button" variant="outline" size="sm" @click="deliveryAreaOpen = true">
                    <MapIcon data-icon="inline-start" /> See the delivery area
                  </Button>
                </template>
              </TimeSlotPicker>

              <template v-if="form.orderType === 'DELIVERY'">
                <Field :data-invalid="!!fieldErrors.deliveryAddress || undefined">
                  <FieldLabel for="checkout-address">Delivery address</FieldLabel>
                  <Input
                    id="checkout-address"
                    v-model="form.deliveryAddress"
                    class="h-10"
                    type="text"
                    autocomplete="street-address"
                    placeholder="Via Roma 1, Cesena"
                    required
                    :aria-invalid="!!fieldErrors.deliveryAddress || undefined"
                  />
                  <FieldError v-if="fieldErrors.deliveryAddress">{{ fieldErrors.deliveryAddress }}</FieldError>
                </Field>
                <div class="grid gap-6 sm:grid-cols-2">
                  <Field :data-invalid="!!fieldErrors.bellName || undefined">
                    <FieldLabel for="checkout-bell">Name on the doorbell</FieldLabel>
                    <Input
                      id="checkout-bell"
                      v-model="form.bellName"
                      class="h-10"
                      type="text"
                      autocomplete="family-name"
                      required
                      :aria-invalid="!!fieldErrors.bellName || undefined"
                    />
                    <FieldError v-if="fieldErrors.bellName">{{ fieldErrors.bellName }}</FieldError>
                  </Field>
                  <Field :data-invalid="!!fieldErrors.customerPhone || undefined">
                    <FieldLabel for="checkout-phone">Phone</FieldLabel>
                    <Input
                      id="checkout-phone"
                      v-model="form.customerPhone"
                      class="h-10"
                      type="tel"
                      autocomplete="tel"
                      inputmode="tel"
                      placeholder="+39 333 1234567"
                      required
                      :aria-invalid="!!fieldErrors.customerPhone || undefined"
                    />
                    <FieldError v-if="fieldErrors.customerPhone">{{ fieldErrors.customerPhone }}</FieldError>
                  </Field>
                </div>
              </template>

              <Field v-else :data-invalid="!!fieldErrors.customerName || undefined">
                <FieldLabel for="checkout-name">Name for pickup</FieldLabel>
                <Input
                  id="checkout-name"
                  v-model="form.customerName"
                  class="h-10"
                  type="text"
                  autocomplete="name"
                  required
                  :aria-invalid="!!fieldErrors.customerName || undefined"
                />
                <FieldError v-if="fieldErrors.customerName">{{ fieldErrors.customerName }}</FieldError>
              </Field>
              </template>
            </FieldGroup>
          </CardContent>
        </Card>

        <Card class="lg:sticky lg:top-24">
          <CardHeader>
            <CardTitle class="text-lg">Order summary</CardTitle>
          </CardHeader>
          <CardContent class="flex flex-col gap-4">
            <ul class="flex flex-col gap-3">
              <li v-for="line in lines" :key="line.itemId" class="flex gap-3 text-sm">
                <span class="font-semibold tabular-nums">{{ line.quantity }}&times;</span>
                <span class="min-w-0 flex-1">{{ line.item.name }}</span>
                <span class="tabular-nums">{{ line.totalLabel }}</span>
              </li>
            </ul>
            <Separator />
            <div class="flex items-baseline justify-between">
              <span class="font-semibold">Total</span>
              <strong class="text-2xl tabular-nums">{{ totalLabel }}</strong>
            </div>
            <Alert v-if="formError" variant="destructive" role="alert">
              <CircleAlertIcon />
              <AlertDescription>{{ formError }}</AlertDescription>
            </Alert>
          </CardContent>
          <CardFooter class="flex-col items-stretch gap-2">
            <Button type="submit" size="lg" class="h-11 w-full" :disabled="submitting || !isOnline">
              <Spinner v-if="submitting" data-icon="inline-start" />
              Place order
            </Button>
            <p class="text-center text-xs text-muted-foreground" role="status">
              {{ isOnline ? 'You will pay on the next page.' : 'You are offline: you can order once you are back online.' }}
            </p>
          </CardFooter>
        </Card>
      </form>
    </StateBlock>
  </div>
</template>
