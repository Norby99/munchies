package com.munchies.restaurant.infrastructure.adapter.dto

import com.munchies.commons.infrastructure.adapter.wireJson
import kotlin.js.JsExport
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/**
 * @property cuisines What the restaurant cooks, by name (see `Cuisine` in restaurant-service), in
 * the manager's order; empty until they choose.
 */
@JsExport
@Serializable
class RestaurantDto(
  val id: String,
  val name: String,
  val address: String,
  val phone: String,
  val email: String,
  val cuisines: Array<String> = emptyArray(),
) {
  fun toJson(): String = wireJson.encodeToString(this)
}
