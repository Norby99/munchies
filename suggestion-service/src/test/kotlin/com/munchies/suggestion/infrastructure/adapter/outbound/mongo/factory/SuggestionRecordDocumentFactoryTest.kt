package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory

import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.SuggestionRecordFixtures.createdAt
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.SuggestionRecordFixtures.failed
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.SuggestionRecordFixtures.succeeded
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.FeedbackDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.SuggestionRecordDocumentFactory.toDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.SuggestionRecordDocumentFactory.toNullableDomain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SuggestionRecordDocumentFactoryTest {

  @Test
  fun `toNullableDomain rebuilds exactly the record written by toDocument`() {
    listOf(succeeded, failed).forEach { record ->
      record.toDocument().toNullableDomain() shouldBe record
    }
  }

  @Test
  fun `toDocument uses the request id as document id and epoch millis for times`() {
    val document = succeeded.toDocument()

    document.id shouldBe "request-1"
    document.createdAt shouldBe createdAt.toEpochMilli()
    document.latencyMs shouldBe 1_250L
  }

  @Test
  fun `toDocument stores stars only on ratings`() {
    succeeded.toDocument().feedback.map { it.signal to it.stars } shouldBe listOf(
      FeedbackDocument.ACCEPTED to null,
      FeedbackDocument.REJECTED to null,
      FeedbackDocument.RATING to 4,
    )
  }

  @Test
  fun `toNullableDomain returns null for an unknown outcome`() {
    succeeded.toDocument().copy(outcome = "TELEPORTED").toNullableDomain().shouldBeNull()
  }

  @Test
  fun `toNullableDomain returns null for an unknown feedback signal`() {
    val document = succeeded.toDocument()
    val unknown = document.feedback.first().copy(signal = "SHRUGGED")

    document.copy(feedback = listOf(unknown)).toNullableDomain().shouldBeNull()
  }

  @Test
  fun `toNullableDomain returns null when the response contradicts the outcome`() {
    failed.toDocument().copy(
      outcome = SuggestionOutcome.SUCCESS.name,
    ).toNullableDomain().shouldBeNull()
  }
}
