<script setup lang="ts">
// The ordering assistant: the customer says what they want, and an AI model proposes orders from one
// or more restaurants. The customer then confirms all of them or some, each with its own time.
//
// Two states, told apart by the URL. "/assistant" asks; "/assistant/:proposalId" shows a proposal, so
// a reload, the back button or signing in again finds it. What the customer wrote and their position
// stay in memory only, as their contact details do.
//
// A confirmation without a clear answer is never repeated by the page: the orders may exist. It reads the
// proposal again, and shows what the service knows about each order.
//
// The status and the budget are always told in the page's own words, above the model's sentence:
// the model can write "ordered" or "within budget" when neither is true.

import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  CircleAlertIcon,
  CircleCheckIcon,
  ClockAlertIcon,
  InfoIcon,
  LocateFixedIcon,
  RotateCwIcon,
  SearchXIcon,
  SparklesIcon,
  Trash2Icon,
  WalletIcon,
} from '@lucide/vue'

import ContactDetails from '@/components/ContactDetails.vue'
import PageHeader from '@/components/PageHeader.vue'
import ProposalRequestForm from '@/components/ProposalRequestForm.vue'
import type { ProposalDraft } from '@/components/ProposalRequestForm.vue'
import ProposedOrderCard from '@/components/ProposedOrderCard.vue'
import ProposedOrderChoice from '@/components/ProposedOrderChoice.vue'
import StateBlock from '@/components/StateBlock.vue'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { ApiError } from '@/api/client'
import * as proposalsApi from '@/api/proposals'
import type { OrderProposal, ProposalRequest, ProposedOrder } from '@/api/proposals'
import { MAX_SEARCH_RADIUS_KM } from '@/api/restaurants'
import { useGeolocation } from '@/composables/useGeolocation'
import { useOnline } from '@/composables/useOnline'
import { useProposalConfirmation } from '@/composables/useProposalConfirmation'
import type { ContactErrors } from '@/utils/contact'
import { formatCents } from '@/utils/money'
import { formatTime } from '@/utils/time'
import type { LoadStatus } from '@/types'

const props = defineProps<{ proposalId?: string }>()

const router = useRouter()
const { isOnline } = useOnline()

const draft = ref<ProposalDraft>({
  request: '',
  by: 'AREA',
  cuisines: [],
  near: null,
  restaurants: [],
  budget: '',
})
const asking = ref(false)
const askError = ref<string | null>(null)
// Set when nothing was found close by: the request to repeat over a larger area.
const widerRequest = ref<ProposalRequest | null>(null)

const proposal = ref<OrderProposal | null>(null)
const status = ref<LoadStatus>('loading')
const loadError = ref<string | null>(null)
const discarding = ref(false)
const discardError = ref<string | null>(null)
const heading = ref<HTMLElement | null>(null)

const confirming = ref(false)
const confirmError = ref<string | null>(null)
/** Set after a confirmation with no answer, when the proposal could not be read again either. */
const uncertain = ref(false)
const checking = ref(false)
// A confirmed proposal stays CONFIRMED when its time is over, so the page keeps track of that itself.
const timeOver = ref(false)

// The orders the customer can still send. An order that may exist is never among them.
const openOrders = computed<ProposedOrder[]>(() => {
  const shown = proposal.value
  const valid = shown?.status === 'PROPOSED' || (shown?.status === 'CONFIRMED' && !timeOver.value)
  if (!shown || !valid || uncertain.value) return []
  return shown.orders.filter((order) => order.status === 'PROPOSED' || order.status === 'REFUSED')
})
const { choices, contact, contactErrors, slotErrors, problem, chosen, needs, position, validate, reset } =
  useProposalConfirmation(() => openOrders.value)
const chosenCents = computed(() => chosen.value.reduce((sum, order) => sum + order.totalCents, 0))
const isOpen = (order: ProposedOrder): boolean => openOrders.value.includes(order)
const beingSent = computed(() => proposal.value?.orders.some((order) => order.status === 'PLACING') ?? false)

const { locating, locate } = useGeolocation()
const positionUnreadable = ref(false)
const detailErrors = computed<ContactErrors>(() =>
  positionUnreadable.value && !position.value
    ? { ...contactErrors.value, lat: 'Your position could not be read: enter the coordinates by hand, or choose takeaway.' }
    : contactErrors.value,
)

async function usePosition(): Promise<void> {
  const found = await locate()
  positionUnreadable.value = typeof found === 'string'
  if (typeof found === 'string') return
  contact.lat = found.lat.toFixed(6)
  contact.lng = found.lng.toFixed(6)
}

function confirmedBanner({ orders, expiresAt }: OrderProposal) {
  const placed = orders.filter((order) => order.status === 'PLACED').length
  const rest = openOrders.value.length ? ` You can still place the others until ${formatTime(expiresAt)}.` : ''
  if (beingSent.value) {
    return { icon: InfoIcon, title: 'Your orders are being sent', text: 'Check again in a moment.' }
  }
  if (!placed) return { icon: CircleAlertIcon, title: 'Some orders may have been placed', text: `See below.${rest}` }
  return {
    icon: CircleCheckIcon,
    title: placed < orders.length ? `${placed} of ${orders.length} orders placed` : placed > 1 ? 'All orders placed' : 'Order placed',
    text: `Nothing is paid yet: pay each order on its own page.${rest}`,
  }
}

const banner = computed(() => {
  switch (proposal.value?.status) {
    case 'PROPOSED':
      return {
        icon: InfoIcon,
        title: 'Nothing is ordered yet',
        text: `This proposal is valid until ${formatTime(proposal.value.expiresAt)}.`,
      }
    case 'CONFIRMED':
      return confirmedBanner(proposal.value)
    case 'DISCARDED':
      return { icon: Trash2Icon, title: 'You discarded this proposal', text: 'Nothing was ordered.' }
    default:
      return {
        icon: ClockAlertIcon,
        title: 'This proposal has expired',
        text: 'Nothing was ordered. Ask again for one with the dishes available now.',
      }
  }
})

// Every request gets a number. Leaving the page or moving to another proposal starts a new one, so an
// answer that arrives late never replaces what is shown, nor takes the customer back here.
let requestSeq = 0
let expiryTimer: ReturnType<typeof setTimeout> | undefined

onBeforeUnmount(() => {
  requestSeq++
  clearTimeout(expiryTimer)
})

function askMessage(err: unknown, chosen: boolean): string {
  const code = err instanceof ApiError ? err.code : 0
  if (code === 400) return (err as ApiError).message
  if (code === 404) {
    return chosen
      ? 'None of these restaurants can take an order right now.'
      : 'No restaurant there can take an order right now.'
  }
  if (code === 422) return 'Nothing on the menus fits. Try describing it in another way.'
  return 'The assistant is not available right now. Try again in a moment.'
}

async function ask(request: ProposalRequest): Promise<void> {
  if (asking.value) return
  const current = ++requestSeq
  asking.value = true
  askError.value = null
  widerRequest.value = null
  try {
    const answer = await proposalsApi.proposeOrders(request)
    if (current !== requestSeq) return
    show(answer)
    await router.push({ name: 'assistant', params: { proposalId: answer.id } })
  } catch (err) {
    if (current !== requestSeq) return
    askError.value = askMessage(err, request.restaurantIds.length > 0)
    const { near } = request
    if (err instanceof ApiError && err.code === 404 && near && near.radiusKm < MAX_SEARCH_RADIUS_KM) {
      widerRequest.value = { ...request, near: { ...near, radiusKm: MAX_SEARCH_RADIUS_KM } }
    }
  } finally {
    if (current === requestSeq) asking.value = false
  }
}

function askWider(): void {
  if (!widerRequest.value) return
  draft.value.near = widerRequest.value.near
  ask(widerRequest.value)
}

// Counts what was shown, so that a slower read never replaces something newer.
let shownSeq = 0

function show(next: OrderProposal): void {
  shownSeq++
  uncertain.value = false
  proposal.value = next
  status.value = 'ready'
  scheduleExpiry(next)
}

// Reads the proposal once more when it expires. One request, not a polling loop: a moment already
// past is not scheduled again, whatever the clock of this computer says.
function scheduleExpiry(shown: OrderProposal): void {
  clearTimeout(expiryTimer)
  const left = Date.parse(shown.expiresAt) - Date.now()
  timeOver.value = left <= 0
  if (!['PROPOSED', 'CONFIRMED'].includes(shown.status) || left <= 0) return
  expiryTimer = setTimeout(() => {
    timeOver.value = true
    refresh(shown.id)
  }, left + 1000)
}

/** Reads the shown proposal again. If that fails it stays on screen, and the answer is false. */
async function refresh(id: string): Promise<boolean> {
  const before = shownSeq
  try {
    const answer = await proposalsApi.getProposal(id)
    if (props.proposalId === id && shownSeq === before) show(answer)
    return true
  } catch {
    return false
  }
}

async function checkAgain(): Promise<void> {
  if (!proposal.value || checking.value) return
  checking.value = true
  confirmError.value = null
  if (!(await refresh(proposal.value.id))) confirmError.value = 'The proposal could not be read. Check again in a moment.'
  checking.value = false
}

async function confirm(): Promise<void> {
  const id = proposal.value?.id
  if (!id || confirming.value || discarding.value || openOrders.value.length === 0) return
  confirmError.value = null
  const input = validate()
  if (!input) return
  confirming.value = true
  try {
    const answer = await proposalsApi.confirmProposal(id, input)
    if (props.proposalId === id) show(answer)
  } catch (err) {
    if (props.proposalId === id) await afterFailedConfirmation(id, err instanceof ApiError ? err.code : 0)
  } finally {
    confirming.value = false
  }
  if (props.proposalId === id) await focusHeading()
}

async function afterFailedConfirmation(id: string, code: number): Promise<void> {
  if (code === 400) {
    confirmError.value = 'Nothing was ordered: check the times and your details.'
    return
  }
  const readAgain = await refresh(id)
  if (props.proposalId !== id) return
  if (code >= 400 && code < 500) {
    // 409: it has expired, or was confirmed or discarded in another tab.
    confirmError.value = readAgain
      ? 'Nothing was ordered this time: the proposal had changed. This is what it is now.'
      : 'Nothing was ordered this time. Try again in a moment.'
  } else if (readAgain) {
    confirmError.value = 'No clear answer came back. This is what is known about each order now.'
  } else {
    uncertain.value = true
    confirmError.value = 'No answer came back, and the orders may have been placed. Check again, or look in "My orders".'
  }
}

async function load(id: string): Promise<void> {
  const current = ++requestSeq
  status.value = 'loading'
  loadError.value = null
  try {
    const answer = await proposalsApi.getProposal(id)
    if (current === requestSeq) show(answer)
  } catch (err) {
    if (current !== requestSeq) return
    if (err instanceof ApiError && err.code === 404) status.value = 'empty'
    else {
      loadError.value = err instanceof ApiError && err.code !== 0 ? err.message : null
      status.value = 'error'
    }
  }
}

async function discard(): Promise<void> {
  const id = proposal.value?.id
  if (!id || discarding.value || confirming.value) return
  discarding.value = true
  discardError.value = null
  try {
    const answer = await proposalsApi.discardProposal(id)
    if (props.proposalId !== id) return
    show(answer)
    // The button that had the focus is gone.
    await focusHeading()
  } catch (err) {
    if (props.proposalId !== id) return
    // 409: it has expired, or was confirmed in another tab. Show what it is now.
    if (err instanceof ApiError && err.code === 409) await refresh(id)
    else discardError.value = 'The proposal could not be discarded. Nothing was ordered: you can also just leave it.'
  } finally {
    discarding.value = false
  }
}

async function focusHeading(): Promise<void> {
  await nextTick()
  heading.value?.focus()
}

function askAgain(): void {
  router.push({ name: 'assistant' })
}

watch(
  () => props.proposalId,
  async (id) => {
    clearTimeout(expiryTimer)
    discardError.value = null
    confirmError.value = null
    if (proposal.value?.id !== id) reset()
    if (!id) {
      requestSeq++
      proposal.value = null
    } else if (proposal.value?.id === id) {
      // Just proposed: it is already here.
      scheduleExpiry(proposal.value)
      await focusHeading()
    } else {
      asking.value = false
      proposal.value = null
      await load(id)
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="mx-auto max-w-5xl">
    <PageHeader
      eyebrow="Order"
      title="Assistant"
      description="Say what you want, and an AI proposes an order from one or more restaurants."
    />

    <Card v-if="!proposalId" class="max-w-2xl">
      <CardContent class="flex flex-col gap-4">
        <ProposalRequestForm v-model="draft" :asking="asking" :disabled="!isOnline" @ask="ask" />
        <p class="text-sm text-muted-foreground" role="status">
          {{
            asking
              ? 'Reading the menus and choosing dishes: this can take a few seconds.'
              : 'Nothing is ordered until you confirm. For allergies, always ask the restaurant.'
          }}
        </p>
        <Alert v-if="askError" variant="destructive" role="alert">
          <CircleAlertIcon />
          <AlertDescription class="flex flex-col items-start gap-3">
            <p>{{ askError }}</p>
            <Button v-if="widerRequest" type="button" variant="outline" size="sm" @click="askWider">
              Look within {{ MAX_SEARCH_RADIUS_KM }} km
            </Button>
          </AlertDescription>
        </Alert>
      </CardContent>
    </Card>

    <StateBlock
      v-else
      :status="status"
      :error-message="loadError"
      empty-title="Proposal not found"
      empty-body="This link leads to no proposal of yours."
      :empty-icon="SearchXIcon"
      empty-action-label="Ask the assistant"
      @retry="load(proposalId)"
      @empty-action="askAgain"
    >
      <section v-if="proposal" aria-labelledby="proposal-title" class="flex flex-col gap-4">
        <h2 id="proposal-title" ref="heading" tabindex="-1" class="text-xl font-bold outline-none">
          {{ proposal.orders.length === 1 ? 'Your proposal' : `Your proposal, from ${proposal.orders.length} restaurants` }}
        </h2>

        <Alert role="status">
          <component :is="banner.icon" />
          <AlertTitle>{{ banner.title }}</AlertTitle>
          <AlertDescription>{{ banner.text }}</AlertDescription>
        </Alert>
        <Alert v-if="proposal.status === 'PROPOSED' && proposal.overBudgetCents > 0">
          <WalletIcon />
          <AlertTitle>{{ formatCents(proposal.overBudgetCents) }} over your budget</AlertTitle>
          <AlertDescription>
            The total is {{ formatCents(proposal.totalCents) }}. You can still go ahead, or discard the proposal.
          </AlertDescription>
        </Alert>

        <form class="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_320px]" novalidate @submit.prevent="confirm">
          <div class="flex flex-col gap-4">
            <p class="text-sm text-pretty break-words text-muted-foreground">
              <span class="font-medium text-foreground">The assistant says:</span> {{ proposal.rationale }}
            </p>
            <p class="text-sm text-muted-foreground">
              Chosen by an AI, which can be wrong about a dish. For allergies, always ask the restaurant.
            </p>
            <ProposedOrderCard v-for="order in proposal.orders" :key="order.restaurantId" :order="order">
              <ProposedOrderChoice
                v-if="isOpen(order)"
                v-model="choices[order.restaurantId]"
                :order="order"
                :position="position"
                :can-wait="proposal.orders.length > 1"
                :error="slotErrors[order.restaurantId]"
              >
                <template #needs-position>
                  <div class="flex flex-col items-start gap-2 text-sm text-muted-foreground">
                    <p>Share your position to see the delivery times, or enter it under "Your details".</p>
                    <Button type="button" variant="outline" :disabled="locating" @click="usePosition">
                      <Spinner v-if="locating" data-icon="inline-start" />
                      <LocateFixedIcon v-else data-icon="inline-start" />
                      Share my position
                    </Button>
                  </div>
                </template>
              </ProposedOrderChoice>
            </ProposedOrderCard>
            <Card v-if="chosen.length">
              <CardHeader>
                <CardTitle class="text-lg font-bold"><h3>Your details</h3></CardTitle>
              </CardHeader>
              <CardContent>
                <ContactDetails
                  :model-value="contact"
                  :delivery="needs.delivery"
                  :takeaway="needs.takeaway"
                  :errors="detailErrors"
                  :locating="locating"
                  @locate="usePosition"
                />
              </CardContent>
            </Card>
          </div>

          <Card class="lg:sticky lg:top-24">
            <CardHeader>
              <CardTitle class="text-lg">Summary</CardTitle>
            </CardHeader>
            <CardContent class="flex flex-col gap-3">
              <div class="flex items-baseline justify-between">
                <span class="font-semibold">Total</span>
                <strong class="text-2xl tabular-nums">{{ formatCents(proposal.totalCents) }}</strong>
              </div>
              <p v-if="proposal.budgetCents" class="flex justify-between text-sm text-muted-foreground">
                <span>Your budget</span>
                <span class="tabular-nums">{{ formatCents(proposal.budgetCents) }}</span>
              </p>
              <p v-if="openOrders.length && chosen.length < proposal.orders.length" class="flex justify-between text-sm">
                <span>Ordering now</span>
                <span class="font-semibold tabular-nums">{{ formatCents(chosenCents) }}</span>
              </p>
              <Alert v-if="problem || confirmError" role="alert">
                <CircleAlertIcon />
                <AlertDescription>{{ problem ?? confirmError }}</AlertDescription>
              </Alert>
              <Alert v-if="discardError" variant="destructive" role="alert">
                <CircleAlertIcon />
                <AlertDescription>{{ discardError }}</AlertDescription>
              </Alert>
            </CardContent>
            <CardFooter class="flex-col items-stretch gap-2">
              <template v-if="openOrders.length">
                <Button type="submit" size="lg" class="h-11" :disabled="confirming || discarding || !isOnline">
                  <Spinner v-if="confirming" data-icon="inline-start" />
                  {{ chosen.length > 1 ? `Place ${chosen.length} orders` : 'Place order' }}
                </Button>
                <p class="text-center text-xs text-muted-foreground" role="status">
                  {{
                    confirming
                      ? 'Sending to the restaurants: this can take up to half a minute.'
                      : 'Nothing is charged now: you pay each order on its own page.'
                  }}
                </p>
              </template>
              <Button
                v-if="uncertain || beingSent"
                type="button"
                class="h-11"
                :disabled="checking || !isOnline"
                @click="checkAgain"
              >
                <Spinner v-if="checking" data-icon="inline-start" />
                <RotateCwIcon v-else data-icon="inline-start" />
                Check again
              </Button>
              <Button v-if="uncertain" as-child variant="outline" class="h-11">
                <RouterLink :to="{ name: 'my-orders' }">My orders</RouterLink>
              </Button>
              <Button
                v-else-if="proposal.status === 'PROPOSED'"
                type="button"
                variant="outline"
                class="h-11"
                :disabled="discarding || confirming || !isOnline"
                @click="discard"
              >
                <Spinner v-if="discarding" data-icon="inline-start" />
                <Trash2Icon v-else data-icon="inline-start" />
                Discard
              </Button>
              <template v-else>
                <Button v-if="proposal.status === 'CONFIRMED'" as-child variant="outline" class="h-11">
                  <RouterLink :to="{ name: 'my-orders' }">My orders</RouterLink>
                </Button>
                <Button
                  type="button"
                  :variant="proposal.status === 'CONFIRMED' ? 'outline' : 'default'"
                  class="h-11"
                  :disabled="confirming"
                  @click="askAgain"
                >
                  <SparklesIcon data-icon="inline-start" /> Ask again
                </Button>
              </template>
            </CardFooter>
          </Card>
        </form>
      </section>
    </StateBlock>
  </div>
</template>
