// Domain types mirroring the backend DTOs described in ui_specification.md.
// Money is always a decimal string, never a float. Timestamps are epoch-ms strings.

import type { Cuisine } from '@/lib/cuisines'

export type Role = 'CUSTOMER' | 'MANAGER'

export interface User {
  id: string
  username: string
  email: string
  role: Role
  isEmailVerified: boolean
}

export interface Restaurant {
  id: string
  name: string
  address: string
  phone: string
  email: string
  /** In the manager's order; empty until they choose. */
  cuisines: Cuisine[]
}

export interface VariationOption {
  name: string
  additionalPrice: string
}

export interface Variation {
  name: string
  options: VariationOption[]
}

export interface MenuItem {
  id: string
  name: string
  description: string
  price: string
  variations: Variation[]
}

export interface Category {
  id: string
  name: string
  items: MenuItem[]
  variations: Variation[]
}

// Validity — the availability rule engine. The server stores it but never
// evaluates it; utils/validity.ts is the only place "available now" is computed.
export interface AlwaysValidity {
  type: 'always'
}
export interface PeriodValidity {
  type: 'period'
  start: string
  end: string
}
export interface YearlyValidity {
  type: 'yearly'
  startMonth: number
  startDay: number
  endMonth: number
  endDay: number
}
export interface WeeklyValidity {
  type: 'weekly'
  days: number[] // ISO 1 (Mon) .. 7 (Sun)
}
export interface HoursValidity {
  type: 'hours'
  start: string // HH:MM[:SS]
  end: string
}
export interface FromValidity {
  type: 'from'
  start: string
}
export interface UntilValidity {
  type: 'until'
  end: string
}

// No AND variant here: the wire format has no per-rule AND combinator at all — "AND" is expressed
// by list cardinality (a Menu's validity is Validity[], every entry must hold), matching
// restaurant-shared's ValidityDomainMapper.kt exactly. See utils/validity.ts.
export type Validity =
  | AlwaysValidity
  | PeriodValidity
  | YearlyValidity
  | WeeklyValidity
  | HoursValidity
  | FromValidity
  | UntilValidity

export type ValidityType = Validity['type']

// Wire shape of a validity rule, from restaurant-shared's ValidityDto.kt: flat and string-only.
export interface ValidityDto {
  type: 'PERIOD' | 'YEARLY' | 'WEEKLY' | 'HOURS' | 'FROM' | 'UNTIL' | 'ALWAYS'
  value: Record<string, string>
}

export interface Menu {
  id: string
  name: string
  categories: Category[]
  validity: Validity[]
}

// A menu as sent on the wire, before its validity is decoded (see utils/validity.ts).
export type MenuDto = Omit<Menu, 'validity'> & { validity: ValidityDto[] }

export interface MenuSummary {
  id: string
  name: string
}

export type OrderType = 'DELIVERY' | 'TAKEAWAY' | 'DINE_IN'

export type OrderStatus = 'PENDING' | 'PREPARING' | 'READY' | 'ON_THE_WAY' | 'COMPLETED' | 'CANCELLED'

export interface OrderLineItem {
  menuItemId: string
  quantity: number
  // Price of one unit in euro cents, frozen by order-service from the menu when the item was
  // ordered. Ignored in requests: the server always prices items itself.
  unitPriceCents?: number
}

export interface Order {
  orderId: string
  restaurantId: string
  customerId: string
  status: OrderStatus
  items: OrderLineItem[]
  orderType: OrderType
  // Spelled `payed` on the wire (OrderDto in order-shared).
  payed: boolean
  // What the customer owes, in euro cents (sum of the line subtotals). payment-service charges
  // exactly this amount.
  totalCents: number

  estimatedDeliveryTime?: string
  deliveryAddress?: string
  bellName?: string
  customerPhone?: string

  pickupTime?: string
  customerName?: string

  tableNumber?: number
  numberOfGuests?: number
}

// API envelope — success and error share the same shape, branch on `code`.
export interface ApiEnvelope<T> {
  result: T
  code: number
}

export type LoadStatus = 'ready' | 'loading' | 'empty' | 'error'

// A table of a restaurant's dining room, as configured by its manager (restaurant-service).
export interface DiningTable {
  // The number the staff uses for the table, unique within the restaurant.
  number: number
  seats: number
}

// ACCEPTED: the table is booked. CANCELED: freed by the customer (spelled with one L, as on the wire).
export type ReservationStatus = 'ACCEPTED' | 'CANCELED'

// A table reservation (table-reservation-service). `start` and `end` are ISO-8601 UTC instants;
// the length is fixed by the service, the customer only picks the arrival time.
export interface Reservation {
  id: string
  restaurantId: string
  customerId: string
  start: string
  end: string
  numberOfGuests: number
  tableNumber: number
  status: ReservationStatus
}

// ---- Live notifications ----
// Pushed by notification-service over the WebSocket (see stores/live.ts). Mirrors
// notification-service/src/main/ts/domain/model/LiveNotification.ts: keep both in step.

/**
 * An order was placed, paid, advanced or cancelled. `status` and `payed` are its current ones:
 * PENDING and not paid means just placed, PENDING and paid means just paid.
 */
export interface OrderChangedNotification {
  type: 'ORDER_CHANGED'
  orderId: string
  restaurantId: string
  customerId: string
  status: OrderStatus
  payed: boolean
}

export type ReservationChange = 'ACCEPTED' | 'MODIFIED' | 'CANCELED'

/** A table reservation was booked, changed or canceled; carries the reservation as it is now. */
export interface ReservationChangedNotification {
  type: 'RESERVATION_CHANGED'
  change: ReservationChange
  reservationId: string
  restaurantId: string
  customerId: string
  start: string
  end: string
  numberOfGuests: number
  tableNumber: number
}

export type LiveNotification = OrderChangedNotification | ReservationChangedNotification
