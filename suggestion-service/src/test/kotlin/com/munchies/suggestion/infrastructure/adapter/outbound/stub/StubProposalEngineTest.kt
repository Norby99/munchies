package com.munchies.suggestion.infrastructure.adapter.outbound.stub

import com.munchies.suggestion.domain.port.ProposalEngine.ProposalResult.Companion.Drafted
import com.munchies.suggestion.infrastructure.adapter.outbound.fixtures.proposalRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class StubProposalEngineTest {
  private fun orderedFrom(restaurants: Int): List<Pair<String, Int>> {
    val request = proposalRequest(restaurants)
    val drafted = StubProposalEngine().propose(request).shouldBeInstanceOf<Drafted>()
    return request.offer.ordersFrom(drafted.draft)
      .flatMap { it.lines }
      .map { it.itemId.value to it.quantity }
  }

  @Test
  fun `proposes the first dish of the first two restaurants`() {
    orderedFrom(restaurants = 3) shouldBe listOf("dish-1a" to 1, "dish-2a" to 1)
    orderedFrom(restaurants = 1) shouldBe listOf("dish-1a" to 1)
  }

  @Test
  fun `names itself as a stub`() {
    StubProposalEngine().descriptor.provider shouldBe "stub"
  }
}
