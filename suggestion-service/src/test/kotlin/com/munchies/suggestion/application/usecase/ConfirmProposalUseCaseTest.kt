package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.ConfirmProposal.Result
import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand
import com.munchies.suggestion.application.port.inbound.command.ConfirmProposalCommand.ConfirmedOrder
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderDetails
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.domain.port.OrderProposalRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class ConfirmProposalUseCaseTest {
  private val now = Instant.parse("2026-12-26T12:00:00Z")
  private val slot = Instant.parse("2026-12-26T19:00:00Z")
  private val executor = Executors.newCachedThreadPool()

  private val proposal = OrderProposal(
    id = ProposalId("proposal-1"),
    userId = UserId("customer"),
    request = "pizza",
    rationale = "why",
    orders = listOf("a", "b", "c").map {
      val line = ProposedLine(MenuItemId("item-$it"), "Pizza", 1, 850, "")
      ProposedOrder(RestaurantId(it), "Name of $it", listOf(line))
    },
    budgetCents = null,
    engine = EngineDescriptor("fake", "fake", "v1"),
    createdAt = now,
  )

  /** Applies a change only to the version it was read at, as the real one. */
  private open class Proposals(var stored: OrderProposal?) : OrderProposalRepository {
    @Synchronized
    override fun findById(id: ProposalId) = stored?.takeIf { it.id == id }

    @Synchronized
    override fun replace(proposal: OrderProposal): OrderProposal? =
      if (stored?.version != proposal.version) {
        null
      } else {
        proposal.copy(version = proposal.version + 1).also { stored = it }
      }

    override fun save(entity: OrderProposal) = error("Not used")
    override fun update(entity: OrderProposal) = error("Not used")
    override fun delete(entity: OrderProposal) = error("Not used")
  }

  private val sent = CopyOnWriteArrayList<Pair<String, OrderDetails>>()

  private fun placerAnswering(answer: (String) -> Placement) = object : OrderPlacer {
    override fun place(customer: UserId, order: ProposedOrder, details: OrderDetails): Placement {
      customer shouldBe UserId("customer")
      sent += order.restaurantId.value to details
      return answer(order.restaurantId.value)
    }
  }

  private val placing = placerAnswering { placed(it) }

  private fun placed(restaurant: String) = Placement.Placed("order-of-$restaurant", 850)

  private fun useCase(
    repository: OrderProposalRepository,
    placer: OrderPlacer = placing,
    at: Instant = now,
  ) = ConfirmProposalUseCase(repository, placer, executor, Clock.fixed(at, ZoneOffset.UTC))

  private fun takeaway(restaurant: String) =
    ConfirmedOrder(restaurant, "TAKEAWAY", slot.toEpochMilli().toString())

  private fun command(vararg restaurants: String) = ConfirmProposalCommand(
    "customer",
    "proposal-1",
    restaurants.map { takeaway(it) },
    customerName = "Ada",
    customerPhone = "0547123456",
    deliveryAddress = "Via Roma 1",
    bellName = "Rossi",
    lat = 44.1,
    lng = 12.2,
  )

  private fun OrderProposal.placements() = orders.map { it.placement }

  private fun Result.placements() = shouldBeInstanceOf<Result.Sent>().proposal.placements()

  @AfterEach
  fun stop() {
    executor.shutdownNow()
  }

  @Test
  fun `places the chosen orders, each with its own details`() {
    val repository = Proposals(proposal)
    val delivery = ConfirmedOrder("b", "DELIVERY", slot.toEpochMilli().toString())

    val result = useCase(repository)
      .execute(command().copy(orders = listOf(takeaway("a"), delivery)))

    result.placements() shouldBe listOf(placed("a"), placed("b"), Placement.Proposed)
    result shouldBe Result.Sent(repository.stored!!)
    sent shouldContainExactlyInAnyOrder listOf(
      "a" to OrderDetails.Takeaway(slot, "Ada"),
      "b" to OrderDetails.Delivery(slot, "Via Roma 1", "Rossi", "0547123456", 44.1, 12.2),
    )
  }

  @Test
  fun `one refused order does not affect the others, and can be sent again`() {
    val repository = Proposals(proposal)
    val refused = Placement.Refused("That time slot is full")
    val refusingB = placerAnswering { if (it == "b") refused else placed(it) }

    useCase(repository, refusingB).execute(command("a", "b", "c")).placements() shouldBe
      listOf(placed("a"), refused, placed("c"))
    useCase(repository).execute(command("b")).placements() shouldBe
      listOf(placed("a"), placed("b"), placed("c"))
    sent.map { it.first } shouldContainExactlyInAnyOrder listOf("a", "b", "c", "b")
  }

  @Test
  fun `everything is stored as being placed before the first order is sent`() {
    val repository = Proposals(proposal)
    val seen = CopyOnWriteArrayList<List<Placement>>()
    val placer = placerAnswering {
      seen += repository.stored!!.placements()
      placed(it)
    }

    useCase(repository, placer).execute(command("a"))

    seen.single() shouldBe listOf(Placement.Placing(now), Placement.Proposed, Placement.Proposed)
  }

  @Test
  fun `the orders are sent at the same time, and each outcome is stored as it arrives`() {
    val repository = Proposals(proposal)
    val allSent = CountDownLatch(3)
    val placer = placerAnswering { restaurant ->
      allSent.countDown()
      check(allSent.await(5, TimeUnit.SECONDS)) { "The orders wait for each other" }
      // The first one ends last: it sees the outcome of the others already stored.
      if (restaurant == "a") {
        waitUntil { repository.stored!!.placements().drop(1) == listOf(placed("b"), placed("c")) }
      }
      placed(restaurant)
    }

    useCase(repository, placer).execute(command("a", "b", "c")).placements() shouldBe
      listOf(placed("a"), placed("b"), placed("c"))
  }

  private fun waitUntil(condition: () -> Boolean) {
    val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
    while (!condition()) {
      check(System.nanoTime() < end) { "Not true in time" }
      Thread.sleep(5)
    }
  }

  @Test
  fun `of many simultaneous confirmations, only one sends the orders`() {
    val repository = Proposals(proposal)
    val useCase = useCase(repository)

    val results = (1..20).map { executor.submit<Result> { useCase.execute(command("a", "b")) } }
      .map { it.get(10, TimeUnit.SECONDS) }

    results.count { it is Result.Sent } shouldBe 1
    results.count { it == Result.AlreadySent } shouldBe 19
    sent.map { it.first } shouldContainExactlyInAnyOrder listOf("a", "b")
  }

  @Test
  fun `different restaurants can be confirmed at the same time`() {
    val repository = Proposals(proposal)
    val bothSent = CountDownLatch(2)
    val useCase = useCase(
      repository,
      placerAnswering {
        bothSent.countDown()
        check(bothSent.await(5, TimeUnit.SECONDS)) { "The confirmations wait for each other" }
        placed(it)
      },
    )

    listOf("a", "b").map { executor.submit<Result> { useCase.execute(command(it)) } }
      .forEach { it.get(10, TimeUnit.SECONDS).shouldBeInstanceOf<Result.Sent>() }

    repository.stored!!.placements() shouldBe
      listOf(placed("a"), placed("b"), Placement.Proposed)
  }

  @Test
  fun `an unexpected failure leaves that order unknown`() {
    val failing = placerAnswering { if (it == "a") error("Boom") else placed(it) }

    useCase(Proposals(proposal), failing).execute(command("a", "b")).placements() shouldBe
      listOf(Placement.Unknown, placed("b"), Placement.Proposed)
  }

  @Test
  fun `nothing is sent if the confirmation cannot be stored`() {
    val broken = object : Proposals(proposal) {
      override fun replace(proposal: OrderProposal) = error("Database down")
    }

    useCase(broken).execute(command("a")) shouldBe Result.NotSaved
    sent.shouldBeEmpty()
  }

  @Test
  fun `the customer learns the outcome even if it cannot be stored`() {
    val breaking = object : Proposals(proposal) {
      override fun replace(proposal: OrderProposal) =
        if (stored?.version == 0L) super.replace(proposal) else error("Database down")
    }

    useCase(breaking).execute(command("a", "b")).placements() shouldBe
      listOf(placed("a"), placed("b"), Placement.Proposed)
  }

  @Test
  fun `refuses incomplete or impossible details before anything else`() {
    val complete = command("a")
    val delivery = complete.copy(orders = complete.orders.map { it.copy(orderType = "DELIVERY") })
    fun with(change: ConfirmedOrder.() -> ConfirmedOrder) =
      complete.copy(orders = complete.orders.map { it.change() })

    listOf(
      with { copy(orderType = "DINE_IN") },
      with { copy(slotStartEpochMs = "tonight") },
      with { copy(restaurantId = "unknown") },
      complete.copy(customerName = ""),
      complete.copy(orders = emptyList()),
      command("a", "a"),
      delivery.copy(deliveryAddress = ""),
      delivery.copy(bellName = " "),
      delivery.copy(customerPhone = "call me"),
      delivery.copy(lat = null),
      delivery.copy(lng = null),
    ).forEach {
      useCase(Proposals(proposal)).execute(it).shouldBeInstanceOf<Result.InvalidRequest>()
    }
    sent.shouldBeEmpty()
  }

  @Test
  fun `a proposal that is unknown, foreign, expired or discarded is not confirmed`() {
    val confirm = command("a")
    val discarded = proposal.copy(status = ProposalStatus.DISCARDED)

    useCase(Proposals(null)).execute(confirm) shouldBe Result.ProposalNotFound
    useCase(Proposals(proposal)).execute(confirm.copy(userId = "other")) shouldBe
      Result.ProposalNotFound
    useCase(Proposals(proposal), at = proposal.expiresAt).execute(confirm) shouldBe
      Result.ProposalExpired
    useCase(Proposals(discarded)).execute(confirm) shouldBe Result.ProposalDiscarded
    sent.shouldBeEmpty()
  }

  @Test
  fun `the command does not reveal the customer as text`() {
    listOf("Ada", "0547", "Roma", "Rossi", "44.1", "12.2").forEach {
      command("a").toString() shouldNotContain it
    }
  }
}
