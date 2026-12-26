package com.munchies.suggestion.domain.model.proposal

import com.munchies.suggestion.domain.model.Availability
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime
import org.junit.jupiter.api.Test

class ProposalOfferTest {
  private val noon = LocalDateTime.parse("2026-12-26T12:00:00")
  private val pizzeria = Restaurant(RestaurantId("pizzeria"), "Da Mario")
  private val sushiBar = Restaurant(RestaurantId("sushi-bar"), "Kyoto")

  private fun item(id: String, price: Double = 10.0, vararg rules: Availability) =
    MenuItem(MenuItemId(id), "Name of $id", "About $id", price, rules.toList())

  private val offer = ProposalOffer.of(
    mapOf(
      pizzeria to listOf(item("margherita", 8.5), item("water", 2.0)),
      sushiBar to listOf(item("nigiri", 12.0), item("water-2", 3.0)),
    ),
    noon,
  )

  private fun draft(vararg items: DraftItem) = ProposalDraft("why", items.toList())

  private fun quantities(vararg items: DraftItem): Map<String, Int> =
    offer.ordersFrom(draft(*items))
      .flatMap { it.lines }
      .associate { it.itemId.value to it.quantity }

  // --- What is offered ---

  @Test
  fun `every dish gets a key that says nothing of its real id`() {
    val keys = offer.restaurants.map { offered ->
      offered.restaurant to offered.dishes.map { it.key to it.itemId.value }
    }

    keys shouldBe
      listOf(
        pizzeria to listOf("r1i1" to "margherita", "r1i2" to "water"),
        sushiBar to listOf("r2i1" to "nigiri", "r2i2" to "water-2"),
      )
  }

  @Test
  fun `offers only dishes available now, with a usable price, once each`() {
    val offered = ProposalOffer.of(
      mapOf(
        pizzeria to listOf(
          item("closed", 5.0, Availability.Never),
          item("on-two-menus", 5.0, Availability.Never),
          item("on-two-menus", 6.0),
          item("on-two-menus", 7.0),
          item("odd-price", 9.999),
          item("at-the-limit", 1000.0),
          item("over-the-limit", 1000.01),
        ),
        sushiBar to listOf(item("closed-too", 5.0, Availability.Never)),
      ),
      noon,
    )

    offered.restaurants.map { it.restaurant } shouldBe listOf(pizzeria)
    offered.restaurants.single().dishes.map { it.itemId.value to it.priceCents } shouldBe
      listOf("on-two-menus" to 600, "at-the-limit" to 100_000)
  }

  @Test
  fun `offers a limited number of dishes per restaurant`() {
    val menu = (1..61).map { item("item-$it") }

    ProposalOffer.of(mapOf(pizzeria to menu), noon).restaurants.single().dishes shouldHaveSize 60
  }

  @Test
  fun `refuses more restaurants than a proposal can have`() {
    val menus = (1..6).associate {
      Restaurant(
        RestaurantId("r$it"),
        "R$it",
      ) to listOf(item("i$it"))
    }

    shouldThrow<IllegalArgumentException> { ProposalOffer.of(menus, noon) }
  }

  @Test
  fun `is empty when no dish can be offered`() {
    ProposalOffer.of(mapOf(pizzeria to emptyList()), noon).isEmpty shouldBe true
    offer.isEmpty shouldBe false
  }

  // --- From the answer to orders ---

  @Test
  fun `makes one order per restaurant, with names and prices from the menu`() {
    val orders = offer.ordersFrom(
      draft(
        DraftItem("r2i1", 2, "fresh"),
        DraftItem("r1i1", 3, "classic"),
        DraftItem("r2i2", 1, ""),
      ),
    )

    orders shouldBe listOf(
      ProposedOrder(
        pizzeria.id,
        "Da Mario",
        listOf(ProposedLine(MenuItemId("margherita"), "Name of margherita", 3, 850, "classic")),
      ),
      ProposedOrder(
        sushiBar.id,
        "Kyoto",
        listOf(
          ProposedLine(MenuItemId("nigiri"), "Name of nigiri", 2, 1200, "fresh"),
          ProposedLine(MenuItemId("water-2"), "Name of water-2", 1, 300, ""),
        ),
      ),
    )
    orders.map { it.totalCents } shouldBe listOf(2550, 2700)
  }

  @Test
  fun `dishes with the same name in two restaurants stay apart`() {
    val same = ProposalOffer.of(
      mapOf(
        pizzeria to listOf(item("water-1").copy(name = "Water")),
        sushiBar to listOf(item("water-2").copy(name = "Water")),
      ),
      noon,
    )

    same.ordersFrom(draft(DraftItem("r2i1", 1, "")))
      .map { it.restaurantId to it.lines.single().itemId.value } shouldBe
      listOf(sushiBar.id to "water-2")
  }

  @Test
  fun `drops unknown keys and quantities out of range`() {
    quantities(
      DraftItem("r9i9", 1, ""),
      DraftItem("margherita", 1, ""),
      DraftItem("r1i1", 0, ""),
      DraftItem("r1i2", 50, ""),
      DraftItem("r2i1", 51, ""),
      DraftItem("r2i2", -1, ""),
    ) shouldBe mapOf("water" to 50)
  }

  @Test
  fun `adds up a repeated dish, and drops it if that is too many`() {
    quantities(DraftItem("r1i1", 2, "first"), DraftItem("r1i1", 3, "second")) shouldBe
      mapOf("margherita" to 5)
    quantities(DraftItem("r1i1", 50, ""), DraftItem("r1i1", 1, "")) shouldBe emptyMap()
  }

  @Test
  fun `makes no order when nothing in the answer can be used`() {
    offer.ordersFrom(draft()) shouldBe emptyList()
    offer.ordersFrom(draft(DraftItem("r9i9", 1, ""))) shouldBe emptyList()
  }
}
