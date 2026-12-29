// Restaurant CRUD. Routes are plural (`/restaurants/...`), unlike the menu
// family below — a real inconsistency in the API, kept as-is rather than
// "fixed" client-side (see ui_specification.md §11.1).
//
// managerId is always injected server-side from the session cookie
// (CreateRestaurantRequest.addId / UpdateRestaurantRequest.addId /
// DeleteRestaurantRequest.addId / GetManagerRestaurantsRequest.addId, all
// applied in gateway-service via req.user!!.id) — the client never sends its
// own manager id, even though the request DTOs carry the field. Listing is a
// GET with a body (`{}`), same trick already used by verify-email/ — Express
// only parses a body via express.raw() when Content-Type + a body are both
// present, and the internal gateway->restaurant-service axios client only
// forwards a body on methods it's told to (see internal-client.ts).

import { ApiError, http, unwrap } from '@/api/client'
import type { Cuisine } from '@/lib/cuisines'
import type { DiningTable, Restaurant } from '@/types'

const BASE = '/restaurants/'

export interface RestaurantInput {
  name: string
  address: string
  phone: string
  email: string
}

export async function createRestaurant(input: RestaurantInput): Promise<string> {
  return unwrap(http.post(BASE, { managerId: '', ...input }))
}

export async function getRestaurant(restaurantId: string): Promise<Restaurant> {
  return unwrap(http.get(`${BASE}${restaurantId}/`))
}

// Customer search by name or address, matched ignoring case; an empty query lists every
// restaurant. Sorted by name and capped server-side at SEARCH_LIMIT results. With `near`, only the
// restaurants within its radius (straight line), nearest first; those without a location are left out.
// With `cuisines`, only the restaurants that have at least one of them.
export const SEARCH_LIMIT = 50

/** Radius of a "Near me" search, until the customer widens it. */
export const NEAR_RADIUS_KM = 1

/** Largest radius restaurant-service accepts. */
export const MAX_SEARCH_RADIUS_KM = 10

export interface NearFilter extends GeoLocation {
  radiusKm: number
}

export async function searchRestaurants(
  query: string,
  near: NearFilter | null,
  cuisines: Cuisine[],
): Promise<Restaurant[]> {
  const params = {
    q: query,
    lat: near?.lat,
    lng: near?.lng,
    radiusKm: near?.radiusKm,
    cuisine: cuisines.join(',') || undefined,
  }
  return unwrap(http.get(BASE, { params }))
}

export async function listMyRestaurants(): Promise<Restaurant[]> {
  return unwrap(http.request({ method: 'get', url: `${BASE}manager/`, data: {} }))
}

export async function updateRestaurant(restaurantId: string, input: RestaurantInput): Promise<string> {
  return unwrap(http.put(`${BASE}${restaurantId}/`, { managerId: '', ...input }))
}

export async function deleteRestaurant(restaurantId: string): Promise<string> {
  return unwrap(http.delete(`${BASE}${restaurantId}/`))
}

// Scheduling settings read by scheduler-service. Both answer 404 while the restaurant has not set
// them: that is "not configured" (null) for the UI, not an error. Deliveries are offered only once
// both are set.
//
// Customers may read both too (the policy's opening/closing are the restaurant's hours, and the
// location plus the km per trip draw its delivery range on a map); only managers may change
// either setting.

export interface CapacityPolicy {
  slotMinutes: number
  maxCapacityUnits: number
  /** Restaurant-local "HH:MM". */
  opening: string
  closing: string
  prepLeadMinutes: number
  maxAdvanceDays: number
  maxTripsPerSlot: number
  maxTripKmBudget: number
  maxDetourKm: number
}

export interface GeoLocation {
  lat: number
  lng: number
}

async function orNullOn404<T>(call: Promise<T>): Promise<T | null> {
  try {
    return await call
  } catch (err) {
    if (err instanceof ApiError && err.code === 404) return null
    throw err
  }
}

export async function getCapacityPolicy(restaurantId: string): Promise<CapacityPolicy | null> {
  return orNullOn404(unwrap(http.get(`${BASE}${restaurantId}/capacity-policy/`)))
}

export async function updateCapacityPolicy(restaurantId: string, policy: CapacityPolicy): Promise<CapacityPolicy> {
  return unwrap(http.put(`${BASE}${restaurantId}/capacity-policy/`, { managerId: '', ...policy }))
}

export async function getLocation(restaurantId: string): Promise<GeoLocation | null> {
  return orNullOn404(unwrap(http.get(`${BASE}${restaurantId}/location/`)))
}

export async function updateLocation(restaurantId: string, location: GeoLocation): Promise<GeoLocation> {
  return unwrap(http.put(`${BASE}${restaurantId}/location/`, { managerId: '', ...location }))
}

// The dining room tables, used by table-reservation-service to seat each party. Anyone signed in
// may read them (an empty list means the restaurant takes no reservations); only the restaurant's
// manager may replace them, always as a whole layout.
export async function getTables(restaurantId: string): Promise<DiningTable[]> {
  return unwrap(http.get(`${BASE}${restaurantId}/tables/`))
}

export async function updateTables(restaurantId: string, tables: DiningTable[]): Promise<DiningTable[]> {
  return unwrap(http.put(`${BASE}${restaurantId}/tables/`, { managerId: '', tables }))
}

// What the restaurant cooks. Every Restaurant carries its cuisines, so there is no separate read;
// only the restaurant's manager may replace them, always as a whole. Answers the saved ones.
export async function updateCuisines(restaurantId: string, cuisines: Cuisine[]): Promise<Cuisine[]> {
  return unwrap(http.put(`${BASE}${restaurantId}/cuisines/`, { managerId: '', cuisines }))
}

// Delivery zones, read by scheduler-service to decide which deliveries may share a driver: with
// zones, a delivery joins an existing trip only if all its stops lie in a common zone (detour and
// trip budget still apply). Zones may overlap; an address outside every zone still gets delivered,
// on a trip of its own. Without zones, deliveries are batched on detour and trip budget alone.
// Mirrors DeliveryZoneDto in restaurant-shared. Any signed-in user may read them (customers see
// them as preferred areas); only the manager replaces them, always as a whole.

export interface DeliveryZone {
  /** Empty for a zone drawn since the last save: restaurant-service assigns the id. */
  id: string
  name: string
  /** Outer ring of the polygon in drawing order, not closed; at least three vertices. */
  boundary: GeoLocation[]
}

export async function getDeliveryZones(restaurantId: string): Promise<DeliveryZone[]> {
  return unwrap(http.get(`${BASE}${restaurantId}/delivery-zones/`))
}

export async function updateDeliveryZones(restaurantId: string, zones: DeliveryZone[]): Promise<DeliveryZone[]> {
  return unwrap(http.put(`${BASE}${restaurantId}/delivery-zones/`, { managerId: '', zones }))
}

// The kitchen as its staff describe it: input for scheduler-service's capacity agent, which will
// simulate the kitchen to choose how many items one time slot accepts (the agent is not connected
// yet: the scheduler still uses a temporary limit). Times are mean minutes for one item. Answers
// 404 until the manager describes the kitchen. Mirrors KitchenSetupDto in restaurant-shared.
// Manager-only, replaced always as a whole.

/** The order of the two stages: a pizza is topped, then baked; a burger is grilled, then built. */
export type KitchenRoute = 'PREP_THEN_COOK' | 'COOK_THEN_PREP'

/** An oven, a grill...: `places` items cook in it at the same time, each independently. */
export interface CookStation {
  name: string
  places: number
}

export interface KitchenSetup {
  route: KitchenRoute
  /** People preparing items, one item each at a time. */
  prepWorkers: number
  /** At least one. */
  cookStations: CookStation[]
  prepMinutes: number
  /** A worker putting one item into a cook station. */
  loadingMinutes: number
  cookMinutes: number
}

export async function getKitchenSetup(restaurantId: string): Promise<KitchenSetup | null> {
  return orNullOn404(unwrap(http.get(`${BASE}${restaurantId}/kitchen-setup/`)))
}

export async function updateKitchenSetup(restaurantId: string, setup: KitchenSetup): Promise<KitchenSetup> {
  return unwrap(http.put(`${BASE}${restaurantId}/kitchen-setup/`, { managerId: '', ...setup }))
}
