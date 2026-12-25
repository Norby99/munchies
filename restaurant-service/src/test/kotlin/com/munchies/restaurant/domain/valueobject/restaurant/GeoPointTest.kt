package com.munchies.restaurant.domain.valueobject.restaurant

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GeoPointTest {

  @Test
  fun `should accept Riccione`() {
    val point = GeoPoint(lat = 44.0, lng = 12.6522)
    assertEquals(44.0, point.lat)
  }

  @Test
  fun `should reject latitude outside the valid range`() {
    assertThrows<IllegalArgumentException> { GeoPoint(lat = 90.5, lng = 0.0) }
  }

  @Test
  fun `should reject longitude outside the valid range`() {
    assertThrows<IllegalArgumentException> { GeoPoint(lat = 0.0, lng = -180.5) }
  }

  @Test
  fun `should reject non-finite coordinates`() {
    assertThrows<IllegalArgumentException> { GeoPoint(lat = Double.NaN, lng = 0.0) }
  }

  private val cesena = GeoPoint(lat = 44.1391, lng = 12.2431)
  private val forli = GeoPoint(lat = 44.2227, lng = 12.0407)

  @Test
  fun `should be at no distance from itself`() {
    assertEquals(0.0, cesena.distanceKmTo(cesena))
  }

  @Test
  fun `should measure the same straight-line kilometres as scheduler-service`() {
    // What haversineKm in scheduler-service's geo.ts returns for these points.
    assertEquals(18.625525753504387, cesena.distanceKmTo(forli), 1e-9)
  }

  @Test
  fun `should measure the same distance both ways`() {
    assertEquals(cesena.distanceKmTo(forli), forli.distanceKmTo(cesena), 1e-9)
  }
}
