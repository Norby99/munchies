package com.munchies.restaurant.infrastructure.adapter.outbound.mongo.factory

import com.munchies.restaurant.domain.aggregate.Restaurant
import com.munchies.restaurant.domain.valueobject.UserId
import com.munchies.restaurant.domain.valueobject.restaurant.Address
import com.munchies.restaurant.domain.valueobject.restaurant.Cuisine
import com.munchies.restaurant.domain.valueobject.restaurant.Email
import com.munchies.restaurant.domain.valueobject.restaurant.Phone
import com.munchies.restaurant.domain.valueobject.restaurant.RestaurantName
import com.munchies.restaurant.infrastructure.adapter.outbound.mongo.factory.RestaurantDocumentFactory.toDocument
import com.munchies.restaurant.infrastructure.adapter.outbound.mongo.factory.RestaurantDocumentFactory.toDomain
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RestaurantDocumentFactoryTest {

  private fun restaurant(): Restaurant = Restaurant.create(
    managerId = UserId(),
    name = RestaurantName.of("Trattoria da Piero"),
    address = Address.of("Via Roma 1, Cesena"),
    phone = Phone.of("+39 333 1234567"),
    email = Email.of("piero@example.com"),
  )

  @Test
  fun `cuisines are stored by name, in the manager's order, and read back`() {
    val restaurant = restaurant()
    restaurant.updateCuisines(listOf(Cuisine.PIZZA, Cuisine.MIDDLE_EASTERN))

    val document = restaurant.toDocument()

    document.cuisines shouldBe listOf("PIZZA", "MIDDLE_EASTERN")
    document.toDomain().cuisines shouldBe listOf(Cuisine.PIZZA, Cuisine.MIDDLE_EASTERN)
  }

  @Test
  fun `a restaurant without cuisines stays without`() {
    val document = restaurant().toDocument()

    document.cuisines shouldBe emptyList()
    document.toDomain().cuisines shouldBe emptyList()
  }
}
