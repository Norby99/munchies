package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory

import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.OrderProposalFixtures.createdAt
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.OrderProposalFixtures.discardedWithoutBudget
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.OrderProposalFixtures.proposed
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.OrderProposalDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.PlacementDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.OrderProposalDocumentFactory.toDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.OrderProposalDocumentFactory.toNullableDomain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class OrderProposalDocumentFactoryTest {

  @Test
  fun `toNullableDomain rebuilds exactly the proposal written by toDocument`() {
    listOf(proposed, discardedWithoutBudget).forEach { proposal ->
      proposal.toDocument().toNullableDomain() shouldBe proposal
    }
  }

  private fun OrderProposalDocument.withPlacement(placement: PlacementDocument?) =
    copy(orders = orders.map { it.copy(placement = placement) })

  @Test
  fun `toDocument uses epoch millis for times`() {
    val document = proposed.toDocument()

    document.createdAt shouldBe createdAt.toEpochMilli()
    document.expiresAt shouldBe createdAt.toEpochMilli() + 30 * 60 * 1000
  }

  @Test
  fun `toNullableDomain returns null for a document that cannot be a proposal`() {
    val document = proposed.toDocument()

    listOf(
      document.copy(status = "TELEPORTED"),
      document.copy(status = "EXPIRED"),
      document.copy(orders = emptyList()),
      document.copy(orders = document.orders.map { it.copy(lines = emptyList()) }),
      document.withPlacement(null),
      document.withPlacement(PlacementDocument("TELEPORTED")),
      document.withPlacement(PlacementDocument("PLACED", orderId = "order-1")),
      document.withPlacement(PlacementDocument("PLACED", totalCents = 100)),
      document.withPlacement(PlacementDocument("PLACING")),
      document.withPlacement(PlacementDocument("REFUSED")),
    ).forEach { it.toNullableDomain().shouldBeNull() }
  }
}
