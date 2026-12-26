package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.ProposeOrder.Result
import com.munchies.suggestion.application.port.inbound.command.ProposeOrderCommand
import com.munchies.suggestion.domain.model.Availability
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.Restaurant
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SearchArea
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.DraftItem
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalDraft
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalRequest
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.FailedProposal
import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.UnreadableProposal
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantFinder.FinderResult
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class ProposeOrderUseCaseTest {
  /** 12:30 in Rome. */
  private val start = Instant.parse("2026-12-26T11:30:00Z")
  private var now = start
  private val clock = object : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneId.of("Europe/Rome")
    override fun withZone(zone: ZoneId): Clock = error("not needed")
  }

  private fun restaurant(id: String, vararg cuisines: String) =
    Restaurant(RestaurantId(id), "Name of $id", cuisines.toList())

  private fun item(id: String, vararg rules: Availability) =
    MenuItem(MenuItemId(id), "Name of $id", "", 10.0, rules.toList())

  private fun menuOf(vararg items: MenuItem): MenuResult = MenuResult.Companion.Success(
    items.toList(),
  )

  // --- Fakes, answering what each test sets ---

  private var found: FinderResult = FinderResult.Companion.Found(
    listOf(restaurant("a", "PIZZA"), restaurant("b", "SUSHI")),
  )
  private val searches = mutableListOf<Pair<List<String>, SearchArea?>>()
  private val lookups = mutableListOf<List<String>>()
  private val finder = object : RestaurantFinder {
    override fun search(cuisines: List<String>, area: SearchArea?): FinderResult {
      searches += cuisines to area
      return found
    }

    override fun find(ids: List<RestaurantId>): FinderResult {
      lookups += ids.map { it.value }
      return found
    }
  }

  private var menus = mapOf("a" to menuOf(item("pizza")), "b" to menuOf(item("nigiri")))
  private var timePerMenu = Duration.ZERO
  private val menusFetched = mutableListOf<String>()
  private val menuProvider = object : RestaurantMenuProvider {
    override fun getMenu(restaurantId: RestaurantId): MenuResult {
      menusFetched += restaurantId.value
      now += timePerMenu
      return menus.getValue(restaurantId.value)
    }
  }

  /** The answers, in order; the last one is repeated. */
  private var answers = listOf<ProposalResult>(drafted("r1i1" to 2, "r2i1" to 1))
  private var timePerAnswer = Duration.ZERO
  private val asked = mutableListOf<ProposalRequest>()
  private val engine = object : ProposalEngine {
    override val descriptor = EngineDescriptor("fake", "fake", "v1")
    override fun propose(request: ProposalRequest): ProposalResult {
      asked += request
      now += timePerAnswer
      return answers.getOrElse(asked.size - 1) { answers.last() }
    }
  }

  private val repository = mock<OrderProposalRepository>()

  private fun drafted(vararg items: Pair<String, Int>) =
    Drafted(ProposalDraft("why", items.map { (key, quantity) -> DraftItem(key, quantity, "") }))

  private val command = ProposeOrderCommand("customer", "pizza and sushi", requestedAt = start)

  private fun execute(command: ProposeOrderCommand = this.command): Result =
    ProposeOrderUseCase(finder, menuProvider, engine, repository, clock).execute(command)

  private fun proposed(command: ProposeOrderCommand = this.command): OrderProposal =
    execute(command).shouldBeInstanceOf<Result.Proposed>().proposal

  // --- Making a proposal ---

  @Test
  fun `proposes orders to several restaurants, and stores them`() {
    timePerAnswer = Duration.ofSeconds(3)

    val proposal = proposed(command.copy(request = " pizza and sushi ", budgetCents = 2500))

    proposal.userId shouldBe UserId("customer")
    proposal.request shouldBe "pizza and sushi"
    proposal.rationale shouldBe "why"
    proposal.orders.map { it.restaurantName to it.totalCents } shouldBe
      listOf("Name of a" to 2000, "Name of b" to 1000)
    proposal.overBudgetCents shouldBe 500
    proposal.engine shouldBe engine.descriptor
    proposal.status shouldBe ProposalStatus.PROPOSED
    proposal.createdAt shouldBe start.plusSeconds(3)

    val saved = argumentCaptor<OrderProposal>()
    verify(repository).save(saved.capture())
    saved.firstValue shouldBe proposal
    asked.single().run { text to budgetCents } shouldBe ("pizza and sushi" to 2500)
  }

  // --- Finding restaurants ---

  @Test
  fun `searches by cuisine and position`() {
    proposed(command.copy(cuisines = listOf("PIZZA"), lat = 44.1, lng = 12.2, radiusKm = 3.0))

    searches shouldBe listOf(listOf("PIZZA") to SearchArea(44.1, 12.2, 3.0))
    lookups.shouldBeEmpty()
  }

  @Test
  fun `looks up the restaurants the customer chose`() {
    proposed(command.copy(restaurantIds = listOf("a", "b")))

    lookups shouldBe listOf(listOf("a", "b"))
    searches.shouldBeEmpty()
  }

  @Test
  fun `offers five restaurants at most, in turns by cuisine`() {
    val pizzerias = (1..6).map { restaurant("p$it", "PIZZA") }
    found = FinderResult.Companion.Found(pizzerias + restaurant("s1", "SUSHI"))
    menus = (pizzerias.map { it.id.value } + "s1").associateWith { menuOf(item("dish-$it")) }

    proposed(command.copy(cuisines = listOf("PIZZA", "SUSHI")))

    menusFetched shouldBe listOf("p1", "s1", "p2", "p3", "p4")
  }

  @Test
  fun `refuses a request that makes no sense, before calling anything`() {
    listOf(
      command.copy(request = "  "),
      command.copy(request = "a".repeat(501)),
      command.copy(budgetCents = 0),
      command.copy(lat = 44.1),
      command.copy(lng = 12.2),
      command.copy(radiusKm = 2.0),
      command.copy(restaurantIds = (1..6).map { "r$it" }),
      command.copy(restaurantIds = listOf("a", " ")),
      command.copy(restaurantIds = listOf("a"), cuisines = listOf("PIZZA")),
      command.copy(restaurantIds = listOf("a"), lat = 44.1, lng = 12.2),
    ).forEach { withClue(it) { execute(it).shouldBeInstanceOf<Result.InvalidRequest>() } }

    (searches + lookups).shouldBeEmpty()
    asked.shouldBeEmpty()
  }

  @Test
  fun `a search refused by restaurant-service is an invalid request`() {
    found = FinderResult.Companion.InvalidSearch

    execute().shouldBeInstanceOf<Result.InvalidRequest>()
  }

  @Test
  fun `tells no restaurant apart from no answer`() {
    found = FinderResult.Companion.Found(emptyList())
    execute() shouldBe Result.NothingAvailable

    found = FinderResult.Companion.Unavailable
    execute() shouldBe Result.RestaurantsUnavailable
  }

  // --- Menus ---

  @Test
  fun `dishes are available by the local time of the restaurants`() {
    // 12:30 in Rome is 11:30 UTC.
    val lunch = Availability.Hours(LocalTime.of(12, 0), LocalTime.of(14, 0))
    val brunch = Availability.Hours(LocalTime.of(11, 0), LocalTime.of(12, 0))
    menus = mapOf("a" to menuOf(item("pizza", lunch)), "b" to menuOf(item("nigiri", brunch)))

    proposed().orders.flatMap { it.lines }.map { it.itemId.value } shouldBe listOf("pizza")
  }

  @Test
  fun `a restaurant whose menu cannot be fetched is skipped`() {
    menus = menus + ("a" to MenuResult.Companion.Unavailable)
    proposed().orders.map { it.restaurantId.value } shouldBe listOf("b")

    menus = menus + ("a" to MenuResult.Companion.RestaurantNotFound)
    proposed().orders.map { it.restaurantId.value } shouldBe listOf("b")
  }

  @Test
  fun `with nothing to offer, says so only if every menu was read`() {
    val closed = menuOf(item("pizza", Availability.Never))
    val unavailable = MenuResult.Companion.Unavailable

    menus = mapOf("a" to closed, "b" to MenuResult.Companion.RestaurantNotFound)
    execute() shouldBe Result.NothingAvailable
    menus = mapOf("a" to unavailable, "b" to unavailable)
    execute() shouldBe Result.RestaurantsUnavailable
    menus = mapOf("a" to closed, "b" to unavailable)
    execute() shouldBe Result.RestaurantsUnavailable

    asked.shouldBeEmpty()
  }

  @Test
  fun `fetches no further menu after five seconds`() {
    timePerMenu = Duration.ofSeconds(5)

    proposed().orders.map { it.restaurantId.value } shouldBe listOf("a")
    menusFetched shouldBe listOf("a")
  }

  @Test
  fun `fetches the first menu however long the search took`() {
    now = start.plusSeconds(8)

    proposed()
    menusFetched shouldBe listOf("a")
  }

  // --- The engine's answers ---

  @Test
  fun `asks again after an answer that cannot be used`() {
    answers = listOf(UnreadableProposal, drafted("r9i9" to 1), drafted("r1i1" to 1))

    proposed()
    asked shouldHaveSize 3
    menusFetched shouldHaveSize 2
  }

  @Test
  fun `gives up after three attempts, saying what went wrong last`() {
    mapOf(
      UnreadableProposal to Result.UnusableAnswer,
      drafted("r9i9" to 1) to Result.UnusableAnswer,
      FailedProposal to Result.EngineFailed,
    ).forEach { (answer, expected) ->
      asked.clear()
      answers = listOf(answer)
      execute() shouldBe expected
      asked shouldHaveSize 3
    }
    verify(repository, never()).save(any())
  }

  @Test
  fun `takes nothing suitable for an answer`() {
    answers = listOf(drafted())

    execute() shouldBe Result.NothingSuitable
    asked shouldHaveSize 1
  }

  @Test
  fun `asks again only within ten seconds of the request`() {
    answers = listOf(FailedProposal)
    timePerAnswer = Duration.ofSeconds(5)
    execute() shouldBe Result.EngineFailed
    asked shouldHaveSize 2

    asked.clear()
    now = start.plusSeconds(20)
    execute() shouldBe Result.EngineFailed
    asked shouldHaveSize 1
  }

  // --- Storing ---

  @Test
  fun `a proposal that cannot be stored is not given to the customer`() {
    val failing = mock<OrderProposalRepository> {
      on { save(any()) } doThrow IllegalStateException("database down")
    }

    ProposeOrderUseCase(finder, menuProvider, engine, failing, clock).execute(command) shouldBe
      Result.NotSaved
    asked shouldHaveSize 1
  }
}
