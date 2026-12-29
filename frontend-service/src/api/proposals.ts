// Order proposals of the AI assistant behind suggestion-service: the customer says what they want,
// and gets orders from one or more restaurants. Nothing is ordered until they confirm. The user id
// is set by the gateway from the session.
//
// Mirrors ProposeOrderRequest, ConfirmProposalRequest, DiscardProposalRequest and OrderProposalDTO in
// suggestion-shared.
// An answer usually takes a few seconds; the gateway gives up after 45.

import { http, unwrap } from '@/api/client'
import type { NearFilter } from '@/api/restaurants'
import type { Cuisine } from '@/lib/cuisines'

/** Longest request text the service accepts. */
export const MAX_REQUEST_LENGTH = 500
/** Most restaurants one proposal can be asked from. */
export const MAX_RESTAURANTS = 5

export interface ProposalRequest {
  /** What the customer wants, in their own words. It does not choose the restaurants. */
  request: string
  /** They replace the search: with any, `cuisines` must be empty and `near` null. */
  restaurantIds: string[]
  cuisines: Cuisine[]
  near: NearFilter | null
  /** A proposal can still exceed it: see `overBudgetCents`. */
  budgetCents: number | null
}

export interface ProposedLine {
  itemId: string
  name: string
  quantity: number
  /** The menu price, without variations. */
  unitPriceCents: number
  /** Written by the model. */
  reason: string
}

/**
 * `PROPOSED`: not sent. `PLACING`: being sent. `PLACED`: it exists, unpaid. `REFUSED`: it does not exist,
 * and can be sent again. `UNKNOWN`: it may exist, and must never be sent again.
 */
export type ProposedOrderStatus = 'PROPOSED' | 'PLACING' | 'PLACED' | 'REFUSED' | 'UNKNOWN'

/** The part of a proposal that one restaurant would prepare. */
export interface ProposedOrder {
  restaurantId: string
  restaurantName: string
  lines: ProposedLine[]
  /** The total as proposed. */
  totalCents: number
  status: ProposedOrderStatus
  /** Once `PLACED`. */
  orderId: string | null
  /** Once `PLACED`: it differs from `totalCents` if the menu changed in the meantime. */
  placedTotalCents: number | null
  /** Why it was `REFUSED`. */
  failure: string | null
}

/** `CONFIRMED`: at least one of its orders was sent. `EXPIRED`: 30 minutes went by. */
export type ProposalStatus = 'PROPOSED' | 'CONFIRMED' | 'DISCARDED' | 'EXPIRED'

export interface OrderProposal {
  id: string
  status: ProposalStatus
  /** One sentence written by the model, which can be wrong about the budget or say "ordered". */
  rationale: string
  orders: ProposedOrder[]
  totalCents: number
  budgetCents: number | null
  /** How much the total exceeds the budget; 0 if it does not. */
  overBudgetCents: number
  /** ISO-8601 instant. */
  expiresAt: string
}

/** The orders to place. The contact details are shared, and only those that their types need are sent. */
export interface ConfirmationInput {
  orders: { restaurantId: string; orderType: 'DELIVERY' | 'TAKEAWAY'; slotStartEpochMs: string }[]
  customerName?: string
  customerPhone?: string
  deliveryAddress?: string
  bellName?: string
  lat?: number
  lng?: number
}

const BASE = '/suggestion/proposals'

export async function proposeOrders(input: ProposalRequest): Promise<OrderProposal> {
  const { request, restaurantIds, cuisines, near, budgetCents } = input
  // An empty position or budget is left out, not sent as null.
  const dto = { request, restaurantIds, cuisines, ...near, budgetCents: budgetCents ?? undefined }
  return unwrap(http.post(BASE, { dto }))
}

/** 404 also when the proposal belongs to somebody else. */
export async function getProposal(proposalId: string): Promise<OrderProposal> {
  return unwrap(http.get(`${BASE}/${encodeURIComponent(proposalId)}`))
}

/**
 * Places orders. A success only means that they were sent: each order of the answer tells what became
 * of it. A 4xx means that nothing was sent; anything else that orders may exist, so read the proposal
 * again instead of repeating the call.
 */
export async function confirmProposal(proposalId: string, input: ConfirmationInput): Promise<OrderProposal> {
  return unwrap(http.post(`${BASE}/${encodeURIComponent(proposalId)}/confirm`, { dto: input }))
}

/** 409 when it has expired or was confirmed in the meantime. */
export async function discardProposal(proposalId: string): Promise<OrderProposal> {
  return unwrap(http.post(`${BASE}/${encodeURIComponent(proposalId)}/discard`, {}))
}
