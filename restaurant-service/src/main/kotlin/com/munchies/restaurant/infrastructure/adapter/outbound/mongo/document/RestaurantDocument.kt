package com.munchies.restaurant.infrastructure.adapter.outbound.mongo.document

import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import java.time.LocalDateTime

@MappedEntity
data class RestaurantDocument(
  @field:Id
  val id: String,
  val managerId: String,
  val name: String,
  val address: String,
  val phone: String,
  val email: String,
  val createdAt: LocalDateTime,
  val updatedAt: LocalDateTime,
  val capacityPolicy: CapacityPolicyData? = null,
  val location: GeoPointData? = null,
  val tables: List<TableData> = emptyList(),
  val deliveryZones: List<DeliveryZoneData> = emptyList(),
  val kitchenSetup: KitchenSetupData? = null,
  val cuisines: List<String> = emptyList(),
)
