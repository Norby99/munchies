// What the customer fills in to confirm a proposal: for each restaurant, delivery or takeaway and a
// time, or "not now"; and their contact details, once for all of them. Kept in memory only.

import { computed, reactive, ref, watch } from 'vue'

import type { ConfirmationInput, ProposedOrder } from '@/api/proposals'
import { useSessionStore } from '@/stores/session'
import { deliveryErrors, positionOf, takeawayErrors } from '@/utils/contact'
import type { ContactErrors, ContactForm } from '@/utils/contact'
import { toDateInput } from '@/utils/time'

export interface OrderChoice {
  receiveAs: 'DELIVERY' | 'TAKEAWAY' | 'LATER'
  /** "YYYY-MM-DD". */
  date: string
  /** Start of the slot, in epoch ms as a string; '' = none. */
  slot: string
}

/** @param open The orders that can still be sent. */
export function useProposalConfirmation(open: () => ProposedOrder[]) {
  const session = useSessionStore()

  const choices = reactive<Record<string, OrderChoice>>({})
  const contact = reactive<ContactForm>({
    deliveryAddress: '',
    bellName: '',
    customerPhone: '',
    customerName: session.user?.username ?? '',
    lat: '',
    lng: '',
  })

  // Synchronous: the page renders a choice for every open order.
  watch(
    open,
    (orders) => {
      for (const { restaurantId } of orders) {
        choices[restaurantId] ??= { receiveAs: 'DELIVERY', date: toDateInput(new Date()), slot: '' }
      }
    },
    { immediate: true, flush: 'sync' },
  )

  /** The orders to send now. */
  const chosen = computed(() => open().filter((order) => choices[order.restaurantId].receiveAs !== 'LATER'))
  const position = computed(() => positionOf(contact))
  const needs = computed(() => {
    const types = chosen.value.map((order) => choices[order.restaurantId].receiveAs)
    return { delivery: types.includes('DELIVERY'), takeaway: types.includes('TAKEAWAY') }
  })

  // Errors show from the first attempt to send, and go away as soon as they are corrected.
  const attempted = ref(false)
  const contactErrors = computed<ContactErrors>(() => ({
    ...(attempted.value && needs.value.delivery ? deliveryErrors(contact) : {}),
    ...(attempted.value && needs.value.takeaway ? takeawayErrors(contact) : {}),
  }))
  /** By restaurant id. */
  const slotErrors = computed<Record<string, string>>(() =>
    Object.fromEntries(
      chosen.value
        .filter(({ restaurantId }) => attempted.value && !choices[restaurantId].slot)
        .map(({ restaurantId }) => [restaurantId, 'Choose a time.']),
    ),
  )
  const problem = computed(() => {
    if (!attempted.value || open().length === 0) return null
    if (chosen.value.length === 0) return 'Choose at least one restaurant.'
    const missing = { ...slotErrors.value, ...contactErrors.value }
    return Object.keys(missing).length > 0 ? 'Some fields need your attention.' : null
  })

  /** What to send, or null while something is missing: see `problem`. */
  function validate(): ConfirmationInput | null {
    attempted.value = true
    if (problem.value) return null
    attempted.value = false
    return {
      orders: chosen.value.map(({ restaurantId }) => ({
        restaurantId,
        orderType: choices[restaurantId].receiveAs === 'DELIVERY' ? 'DELIVERY' : 'TAKEAWAY',
        slotStartEpochMs: choices[restaurantId].slot,
      })),
      ...(needs.value.takeaway ? { customerName: contact.customerName.trim() } : {}),
      ...(needs.value.delivery
        ? {
            customerPhone: contact.customerPhone.trim(),
            deliveryAddress: contact.deliveryAddress.trim(),
            bellName: contact.bellName.trim(),
            ...position.value!,
          }
        : {}),
    }
  }

  /** Forgets the choices, for another proposal. The contact details stay. */
  function reset(): void {
    for (const id of Object.keys(choices)) delete choices[id]
    attempted.value = false
  }

  return { choices, contact, contactErrors, slotErrors, problem, chosen, needs, position, validate, reset }
}
