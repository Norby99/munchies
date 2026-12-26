<script setup lang="ts">
// The ordering assistant: the customer says what they want, and an AI model proposes orders from one
// or more restaurants. Nothing is ordered here.
//
// Two states, told apart by the URL. "/assistant" asks; "/assistant/:proposalId" shows a proposal, so
// a reload, the back button or signing in again finds it. What the customer wrote and their position
// stay in memory only.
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
  SearchXIcon,
  SparklesIcon,
  Trash2Icon,
  WalletIcon,
} from '@lucide/vue'

import PageHeader from '@/components/PageHeader.vue'
import ProposalRequestForm from '@/components/ProposalRequestForm.vue'
import type { ProposalDraft } from '@/components/ProposalRequestForm.vue'
import ProposedOrderCard from '@/components/ProposedOrderCard.vue'
import StateBlock from '@/components/StateBlock.vue'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { ApiError } from '@/api/client'
import * as proposalsApi from '@/api/proposals'
import type { OrderProposal, ProposalRequest } from '@/api/proposals'
import { MAX_SEARCH_RADIUS_KM } from '@/api/restaurants'
import { useOnline } from '@/composables/useOnline'
import { formatCents } from '@/utils/money'
import { formatTime } from '@/utils/time'
import type { LoadStatus } from '@/types'

const props = defineProps<{ proposalId?: string }>()

const router = useRouter()
const { isOnline } = useOnline()

const draft = ref<ProposalDraft>({ request: '', cuisines: [], near: null, budget: '' })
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

const banner = computed(() => {
  switch (proposal.value?.status) {
    case 'PROPOSED':
      return {
        icon: InfoIcon,
        title: 'Nothing is ordered yet',
        text: `This proposal is valid until ${formatTime(proposal.value.expiresAt)}.`,
      }
    case 'CONFIRMED':
      return { icon: CircleCheckIcon, title: 'You confirmed this proposal', text: 'Find its orders in "My orders".' }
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

function askMessage(err: unknown): string {
  const code = err instanceof ApiError ? err.code : 0
  if (code === 400) return (err as ApiError).message
  if (code === 404) return 'No restaurant there can take an order right now.'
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
    askError.value = askMessage(err)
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

function show(next: OrderProposal): void {
  proposal.value = next
  status.value = 'ready'
  scheduleExpiry(next)
}

// Reads the proposal once more when it expires. One request, not a polling loop: a moment already
// past is not scheduled again, whatever the clock of this computer says.
function scheduleExpiry(shown: OrderProposal): void {
  clearTimeout(expiryTimer)
  const left = Date.parse(shown.expiresAt) - Date.now()
  if (shown.status !== 'PROPOSED' || left <= 0) return
  expiryTimer = setTimeout(() => refresh(shown.id), left + 1000)
}

/** Reads the shown proposal again, keeping it on screen if that fails. */
async function refresh(id: string): Promise<void> {
  try {
    const answer = await proposalsApi.getProposal(id)
    if (props.proposalId === id) show(answer)
  } catch {
    // The service checks the expiry anyway, on every action.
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
  if (!id || discarding.value) return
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

        <div class="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_320px]">
          <div class="flex flex-col gap-4">
            <p class="text-sm text-pretty break-words text-muted-foreground">
              <span class="font-medium text-foreground">The assistant says:</span> {{ proposal.rationale }}
            </p>
            <ProposedOrderCard v-for="order in proposal.orders" :key="order.restaurantId" :order="order" />
            <p class="text-sm text-muted-foreground">
              Chosen by an AI, which can be wrong about a dish. For allergies, always ask the restaurant.
            </p>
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
              <Alert v-if="discardError" variant="destructive" role="alert">
                <CircleAlertIcon />
                <AlertDescription>{{ discardError }}</AlertDescription>
              </Alert>
            </CardContent>
            <CardFooter class="flex-col items-stretch gap-2">
              <Button
                v-if="proposal.status === 'PROPOSED'"
                variant="outline"
                class="h-11"
                :disabled="discarding || !isOnline"
                @click="discard"
              >
                <Spinner v-if="discarding" data-icon="inline-start" />
                <Trash2Icon v-else data-icon="inline-start" />
                Discard
              </Button>
              <template v-else>
                <Button v-if="proposal.status === 'CONFIRMED'" as-child class="h-11">
                  <RouterLink :to="{ name: 'my-orders' }">My orders</RouterLink>
                </Button>
                <Button :variant="proposal.status === 'CONFIRMED' ? 'outline' : 'default'" class="h-11" @click="askAgain">
                  <SparklesIcon data-icon="inline-start" /> Ask again
                </Button>
              </template>
            </CardFooter>
          </Card>
        </div>
      </section>
    </StateBlock>
  </div>
</template>
