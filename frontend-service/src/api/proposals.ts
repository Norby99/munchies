// Order proposals of the AI assistant behind suggestion-service: the customer says what they want,
// and gets orders from one or more restaurants. Nothing is ordered until they confirm. The user id
// is set by the gateway from the session.
//
// Mirrors ProposeOrderRequest, DiscardProposalRequest and OrderProposalDTO in suggestion-shared.
// An answer usually takes a few seconds; the gateway gives up after 45.

import { http, unwrap } from '@/api/client'
import type { NearFilter } from '@/api/restaurants'
import type { Cuisine } from '@/lib/cuisines'

/** Longest request text the service accepts. */
export const MAX_REQUEST_LENGTH = 500

export interface ProposalRequest {
  /** What the customer wants, in their own words. It does not choose the restaurants. */
  request: string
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

/** The part of a proposal that one restaurant would prepare. */
export interface ProposedOrder {
  restaurantId: string
  restaurantName: string
  lines: ProposedLine[]
  totalCents: number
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

const BASE = '/suggestion/proposals'

export async function proposeOrders({ request, cuisines, near, budgetCents }: ProposalRequest): Promise<OrderProposal> {
  // An empty position or budget is left out, not sent as null.
  const dto = { request, cuisines, ...near, budgetCents: budgetCents ?? undefined }
  return unwrap(http.post(BASE, { dto }))
}

/** 404 also when the proposal belongs to somebody else. */
export async function getProposal(proposalId: string): Promise<OrderProposal> {
  return unwrap(http.get(`${BASE}/${encodeURIComponent(proposalId)}`))
}

/** 409 when it has expired or was confirmed in the meantime. */
export async function discardProposal(proposalId: string): Promise<OrderProposal> {
  return unwrap(http.post(`${BASE}/${encodeURIComponent(proposalId)}/discard`, {}))
}
