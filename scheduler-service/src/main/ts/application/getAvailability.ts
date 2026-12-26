import { AvailableRange, availableRanges, generateSlots } from "../domain/model/availability";
import { CapacityPolicy } from "../domain/model/capacityPolicy";
import { DeliveryZone } from "../domain/model/deliveryZone";
import { OrderType } from "../domain/model/booking";
import { GeoPoint, isValidGeoPoint } from "../domain/model/geo";
import { planDeliveryPlacement } from "../domain/model/trip";
import { BookingRepository } from "../domain/ports/bookingRepository";
import { TripRepository } from "../domain/ports/tripRepository";
import { DeliveryGate } from "./deliveryGate";
import { PolicyResolver } from "./policyResolver";
import { badRequest } from "./errors";

export interface AvailabilityQuery {
  restaurantId: string;
  dateIso: string;
  orderType?: OrderType;
  /** Required for DELIVERY: a slot is only offered if a trip can take this address. */
  deliveryLocation?: GeoPoint;
}

/**
 * Why a DELIVERY query has no slots on any day, because of the address itself:
 * - TOO_FAR: the address is beyond the restaurant's delivery range, i.e. even a trip of its own
 *   (there and back) would exceed the restaurant's km budget per trip.
 * Null otherwise, including when the slots of this day are simply taken: another day may work.
 * Delivery zones never cause it: they only decide which deliveries may share a trip.
 */
export type DeliveryUnavailableReason = "TOO_FAR";

export interface AvailabilityResult {
  restaurantId: string;
  date: string;
  orderType: OrderType | null;
  slotMinutes: number;
  maxCapacityUnits: number;
  ranges: AvailableRange[];
  unavailableReason: DeliveryUnavailableReason | null;
}

const ORDER_TYPES: OrderType[] = ["DELIVERY", "TAKEAWAY", "DINE_IN"];

/**
 * "Given how many orders I have now and how many I can handle, what hours are open?"
 * For DELIVERY it also asks whether a trip can take this address in each slot, so the
 * customer is never offered a slot that would fail at confirmation.
 */
export class GetAvailability {
  constructor(
    private readonly policies: PolicyResolver,
    private readonly bookings: BookingRepository,
    private readonly trips: TripRepository,
    private readonly delivery: DeliveryGate,
    private readonly now: () => number = () => Date.now(),
  ) {}

  async execute(query: AvailabilityQuery): Promise<AvailabilityResult> {
    if (query.orderType && !ORDER_TYPES.includes(query.orderType)) {
      throw badRequest(`Unknown orderType "${query.orderType}"`);
    }
    const isDelivery = query.orderType === "DELIVERY";
    if (isDelivery && !isValidGeoPoint(query.deliveryLocation)) {
      throw badRequest("deliveryLocation {lat, lng} is required for DELIVERY availability");
    }

    let policy: CapacityPolicy;
    let origin: GeoPoint | null = null;
    let zones: DeliveryZone[] = [];
    if (isDelivery) {
      const setup = await this.delivery.resolve(query.restaurantId);
      if (!setup) {
        return {
          restaurantId: query.restaurantId,
          date: query.dateIso,
          orderType: query.orderType ?? null,
          slotMinutes: 0,
          maxCapacityUnits: 0,
          ranges: [],
          unavailableReason: null,
        };
      }
      policy = setup.policy;
      origin = setup.origin;
      zones = setup.zones;
    } else {
      policy = await this.policies.resolve(query.restaurantId);
    }

    const slots = generateSlots(query.dateIso, policy); // throws RangeError -> mapped to 400
    const booked = await this.bookings.sumActiveWeightBySlot(
      query.restaurantId,
      slots.map((s) => s.startEpochMs),
    );
    let ranges = availableRanges(slots, booked, policy, this.now());
    let unavailableReason: DeliveryUnavailableReason | null = null;

    if (isDelivery && origin && query.deliveryLocation) {
      const point = query.deliveryLocation;
      // Placing the address on an empty slot answers the question that does not depend on the
      // slot (is it within range at all?), so the customer is told why no day will work.
      const probe = planDeliveryPlacement(origin, [], point, policy, zones);
      if (probe.kind === "rejected" && probe.reason === "too_far") {
        unavailableReason = "TOO_FAR";
        ranges = [];
      }
      const feasible: AvailableRange[] = [];
      for (const range of ranges) {
        const trips = await this.trips.findBySlot(query.restaurantId, range.startEpochMs);
        const plan = planDeliveryPlacement(origin, trips, point, policy, zones);
        if (plan.kind !== "rejected") feasible.push(range);
      }
      ranges = feasible;
    }

    return {
      restaurantId: query.restaurantId,
      date: query.dateIso,
      orderType: query.orderType ?? null,
      slotMinutes: policy.slotMinutes,
      maxCapacityUnits: policy.maxCapacityUnits,
      ranges,
      unavailableReason,
    };
  }
}
