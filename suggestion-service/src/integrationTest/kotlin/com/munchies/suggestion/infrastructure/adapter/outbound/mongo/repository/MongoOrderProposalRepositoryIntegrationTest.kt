package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.repository

import com.mongodb.client.MongoClient
import com.munchies.suggestion.application.port.inbound.ConfirmProposal
import com.munchies.suggestion.application.port.inbound.DiscardProposal
import com.munchies.suggestion.application.port.inbound.GetProposal
import com.munchies.suggestion.application.port.inbound.ProposeOrder
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.model.proposal.ProposalStatus
import com.munchies.suggestion.domain.model.proposal.ProposedLine
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.OrderProposalDocumentFactory.toDocument
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.context.ApplicationContext
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional
import org.bson.Document
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.mongodb.MongoDBContainer

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MongoOrderProposalRepositoryIntegrationTest {

  companion object {
    @Container
    @JvmStatic
    private val mongo = MongoDBContainer("mongo:7.0")
  }

  private lateinit var context: ApplicationContext
  private lateinit var repository: MongoOrderProposalRepository
  private lateinit var documents: MongoCrudOrderProposalRepository

  private val proposal = OrderProposal(
    id = ProposalId("proposal-1"),
    userId = UserId("user-1"),
    request = "pizza",
    rationale = "why",
    orders = listOf("restaurant-1", "restaurant-2").map {
      ProposedOrder(
        RestaurantId(it),
        "Name of $it",
        listOf(ProposedLine(MenuItemId("item-of-$it"), "Pizza", 2, 850, "classic")),
      )
    },
    budgetCents = null,
    engine = EngineDescriptor("stub", "none", "none"),
    // Made just now, so that it has not expired. MongoDB keeps the milliseconds.
    createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS),
  )

  @BeforeAll
  fun setup() {
    context = ApplicationContext.run(
      mapOf(
        "mongodb.uri" to "${mongo.connectionString}/suggestion-service",
        "mongodb.package-names[0]" to
          "com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document",
        "suggestion.llm.provider" to "stub",
      ),
      "prod",
    )
    repository = context.getBean(MongoOrderProposalRepository::class.java)
    documents = context.getBean(MongoCrudOrderProposalRepository::class.java)
  }

  @AfterEach
  fun cleanup() {
    documents.deleteAll()
  }

  @AfterAll
  fun tearDown() {
    context.close()
  }

  @Test
  fun `saves and retrieves a proposal, with and without a budget`() {
    val withBudget = proposal.copy(id = ProposalId("proposal-2"), budgetCents = 2500)

    repository.save(proposal)
    repository.save(withBudget)

    repository.findById(proposal.id) shouldBe proposal
    repository.findById(withBudget.id) shouldBe withBudget
  }

  @Test
  fun `an unknown or malformed proposal is not found`() {
    documents.save(proposal.toDocument().copy(status = "TELEPORTED"))

    repository.findById(ProposalId("unknown")).shouldBeNull()
    repository.findById(proposal.id).shouldBeNull()
  }

  @Test
  fun `keeps what became of every order`() {
    listOf(
      Placement.Placing(proposal.createdAt),
      Placement.Placed("order-1", totalCents = 1700),
      Placement.Refused("That time slot is full"),
      Placement.Unknown,
    ).forEachIndexed { index, placement ->
      val changed = proposal.copy(
        id = ProposalId("proposal-of-$index"),
        orders = listOf(proposal.orders[0].copy(placement = placement), proposal.orders[1]),
      )

      repository.save(changed)

      repository.findById(changed.id) shouldBe changed
    }
  }

  @Test
  fun `of two changes to the same version, only the first is stored`() {
    repository.save(proposal)
    val placing = proposal.orders.map { it.copy(placement = Placement.Placing(proposal.createdAt)) }

    val first = repository.replace(proposal.copy(orders = placing))
    val second = repository.replace(proposal.copy(status = ProposalStatus.DISCARDED))

    first shouldBe proposal.copy(orders = placing, version = 1)
    second.shouldBeNull()
    repository.findById(proposal.id) shouldBe first
    shouldThrow<IllegalStateException> { repository.update(proposal) }
  }

  @Test
  fun `of many changes at once, exactly one is stored`() {
    repository.save(proposal)
    val discarded = proposal.copy(status = ProposalStatus.DISCARDED)

    val stored = (1..20).toList().parallelStream()
      .map { Optional.ofNullable(repository.replace(discarded)) }
      .filter { it.isPresent }
      .count()

    stored shouldBe 1L
  }

  @Test
  fun `each change can follow the previous one`() {
    repository.save(proposal)

    val twice = repository.replace(proposal).shouldNotBeNull().let { repository.replace(it) }

    twice shouldBe proposal.copy(version = 2)
  }

  @Test
  fun `a proposal stored before versions and placements existed is not found`() {
    val collection = context.getBean(MongoClient::class.java)
      .getDatabase("suggestion-service").getCollection("order_proposals")
    repository.save(proposal)
    collection.updateMany(
      Document(),
      Document("\$unset", Document("version", "").append("orders.\$[].placement", "")),
    )

    repository.findById(proposal.id).shouldBeNull()
  }

  @Test
  fun `delete removes the proposal`() {
    repository.save(proposal)

    repository.delete(proposal)

    repository.findById(proposal.id).shouldBeNull()
  }

  @Test
  fun `the use cases are wired to the database, and discarding lasts`() {
    repository.save(proposal)

    context.getBean(DiscardProposal::class.java).execute("user-1", "proposal-1") shouldBe
      DiscardProposal.Result.Discarded(
        proposal.copy(status = ProposalStatus.DISCARDED, version = 1),
      )

    context.getBean(GetProposal::class.java).execute("user-1", "proposal-1")
      .shouldNotBeNull().status shouldBe ProposalStatus.DISCARDED
    documents.count() shouldBe 1L
    context.getBean(ProposeOrder::class.java).shouldNotBeNull()
    context.getBean(ConfirmProposal::class.java).shouldNotBeNull()
  }
}
