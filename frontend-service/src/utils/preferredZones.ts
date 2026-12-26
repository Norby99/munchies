// Turns the manager's delivery zones into the preferred areas a customer sees on the delivery area
// map (DeliveryAreaMap). Zones that overlap or touch are merged into one shape: a customer only
// needs to know where deliveries are preferred, not how the manager split that area into zones.
// The manager's own map (MapZoneEditor) keeps every zone separate, since that is what they edit.
//
// The union is computed with polygon-clipping, which works on [x, y] pairs: longitude first.

import polygonClipping, { type MultiPolygon, type Polygon, type Ring } from 'polygon-clipping'

import type { DeliveryZone, GeoLocation } from '@/api/restaurants'

/** One merged area: its outline, any holes left inside it, and the zones it is made of. */
export interface PreferredArea {
  /** The first ring is the outline, the others are holes. */
  rings: GeoLocation[][]
  /** Names of the manager's zones merged into this area, for its tooltip. */
  zoneNames: string[]
}

function toPolygon(zone: DeliveryZone): Polygon {
  const ring: Ring = zone.boundary.map((p) => [p.lng, p.lat])
  return [ring]
}

function toRings(polygon: Polygon): GeoLocation[][] {
  return polygon.map((ring) => ring.map(([lng, lat]) => ({ lat, lng })))
}

/** Merges zones that overlap or touch; zones apart from all others stay as they are. */
export function preferredAreas(zones: readonly DeliveryZone[]): PreferredArea[] {
  // A zone needs at least three corners to have an area; restaurant-service enforces it too.
  const valid = zones.filter((z) => z.boundary.length >= 3)
  if (valid.length === 0) return []
  const polygons = valid.map(toPolygon)
  const merged: MultiPolygon = polygonClipping.union(polygons[0], ...polygons.slice(1))

  return merged.map((piece) => ({
    rings: toRings(piece),
    // A zone belongs to this piece if adding it to the piece still gives a single shape.
    zoneNames: valid
      .filter((_, i) => polygonClipping.union(piece, polygons[i]).length === 1)
      .map((z) => z.name),
  }))
}
