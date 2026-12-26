// Dish suggestions for one restaurant, written by the AI model behind suggestion-service. The
// service reads the menu itself: only the restaurant and the customer's wishes are sent. The user id
// is set by the gateway from the session.
//
// An answer usually takes a few seconds; the gateway gives up after 45.

import { http, unwrap } from '@/api/client'

export interface SuggestedMenuItem {
  itemId: string
  reason: string
}

export interface Suggestion {
  /** One sentence explaining the choice. */
  rationale: string
  confidence: { level: 'HIGH' | 'MEDIUM' | 'LOW' }
  /** Dishes on any menu of the restaurant, also one not available now; empty when nothing fits. */
  suggestedMenuItems: SuggestedMenuItem[]
  suggestionId: string | null
}

export async function suggestDishes(restaurantId: string, wishes: string): Promise<Suggestion> {
  const preference = wishes.trim()
  const dto = { userId: '', restaurantId, userPreferences: preference ? [{ preference }] : [] }
  return unwrap(http.post('/suggestion', { dto }))
}

export type FeedbackSignal = 'ACCEPTED' | 'REJECTED'

// What the customer thinks of one suggested dish. The latest feedback on a dish is the one that
// counts; there is no way to withdraw it. Dishes liked here are given to the model as a hint of the
// customer's taste in their next suggestions at this restaurant.
export async function sendFeedback(suggestionId: string, itemId: string, signal: FeedbackSignal): Promise<string> {
  return unwrap(http.post(`/suggestion/${suggestionId}/feedback`, { dto: { userId: '', signal, itemId } }))
}
