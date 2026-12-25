package com.munchies.restaurant.domain.valueobject.restaurant

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A WGS84 coordinate. Used for the restaurant's own location, which scheduler-service needs
 * to measure delivery detours in straight-line kilometres, and to find restaurants near a point.
 */
data class GeoPoint(
  val lat: Double,
  val lng: Double,
) {
  init {
    require(
      lat.isFinite() && lat in -MAX_LAT..MAX_LAT,
    ) { "lat must be a finite number in [-90, 90]" }
    require(
      lng.isFinite() && lng in -MAX_LNG..MAX_LNG,
    ) { "lng must be a finite number in [-180, 180]" }
  }

  /**
   * Straight-line (great-circle) distance to [other], in km. Not a road distance.
   *
   * Same haversine formula and Earth radius as `haversineKm` in scheduler-service, so that both
   * services measure the same distance between two points.
   */
  fun distanceKmTo(other: GeoPoint): Double {
    val sinHalfLat = sin(Math.toRadians(other.lat - lat) / 2)
    val sinHalfLng = sin(Math.toRadians(other.lng - lng) / 2)
    val h = sinHalfLat * sinHalfLat +
      cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sinHalfLng * sinHalfLng
    // Rounding can push h just above 1 for opposite points, where asin is undefined.
    return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(h)))
  }

  private companion object {
    /** Largest absolute latitude, in degrees (the poles). */
    const val MAX_LAT = 90.0

    /** Largest absolute longitude, in degrees (the antimeridian). */
    const val MAX_LNG = 180.0

    const val EARTH_RADIUS_KM = 6371.0
  }
}
