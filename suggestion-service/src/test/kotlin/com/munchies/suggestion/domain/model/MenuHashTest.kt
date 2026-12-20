package com.munchies.suggestion.domain.model

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test

class MenuHashTest {

  private val pizza = MenuItem(MenuItemId("item-1"), "Pizza", "Cheese pizza", 9.99)
  private val salad = MenuItem(MenuItemId("item-2"), "Salad", "Green salad", 5.0)

  @Test
  fun `hash is a stable SHA-256 hex digest`() {
    MenuHash.of(listOf(pizza, salad)) shouldMatch Regex("[0-9a-f]{64}")
    MenuHash.of(listOf(pizza, salad)) shouldBe MenuHash.of(listOf(pizza, salad))
  }

  @Test
  fun `hash changes with any item field and with the order`() {
    val base = MenuHash.of(listOf(pizza, salad))

    listOf(
      listOf(pizza.copy(id = MenuItemId("item-3")), salad),
      listOf(pizza.copy(name = "Pizza!"), salad),
      listOf(pizza.copy(description = "Tomato pizza"), salad),
      listOf(pizza.copy(price = 10.0), salad),
      listOf(salad, pizza),
      listOf(pizza),
    ).forEach { MenuHash.of(it) shouldNotBe base }
  }

  @Test
  fun `field boundaries cannot be shifted to forge the same hash`() {
    val a = MenuItem(MenuItemId("item-1"), "Pizza", "Cheese", 9.99)
    val b = MenuItem(MenuItemId("item-1"), "PizzaChe", "ese", 9.99)

    MenuHash.of(listOf(a)) shouldNotBe MenuHash.of(listOf(b))
  }
}
