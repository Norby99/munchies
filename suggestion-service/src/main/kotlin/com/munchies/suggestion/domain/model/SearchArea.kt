package com.munchies.suggestion.domain.model

/**
 * Where to look for restaurants. Without [radiusKm], restaurant-service uses its default. This is
 * where the customer is: never log it.
 */
data class SearchArea(val lat: Double, val lng: Double, val radiusKm: Double? = null)
