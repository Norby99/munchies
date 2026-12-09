package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.repository

import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.SuggestionRecordFixtures.failed
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.SuggestionRecordFixtures.succeeded
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.SuggestionRecordDocumentFactory.toDocument
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.micronaut.data.model.Pageable
import java.util.Optional
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class MongoSuggestionRepositoryTest {

  @Test
  fun `findById maps the stored document`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on { findById("request-1") } doReturn Optional.of(succeeded.toDocument())
    }

    MongoSuggestionRepository(crud).findById(SuggestionRequestId("request-1")) shouldBe succeeded
  }

  @Test
  fun `findById returns null when the record does not exist`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on { findById("missing") } doReturn Optional.empty()
    }

    MongoSuggestionRepository(crud).findById(SuggestionRequestId("missing")).shouldBeNull()
  }

  @Test
  fun `findById returns null for a malformed document`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on {
        findById("request-1")
      } doReturn Optional.of(succeeded.toDocument().copy(outcome = "TELEPORTED"))
    }

    MongoSuggestionRepository(crud).findById(SuggestionRequestId("request-1")).shouldBeNull()
  }

  @Test
  fun `findByUser asks for the first page of the given size and skips malformed documents`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on { findByUserIdOrderByCreatedAtDesc("user-1", Pageable.from(0, 3)) } doReturn listOf(
        succeeded.toDocument(),
        succeeded.toDocument().copy(id = "broken", outcome = "TELEPORTED"),
        failed.toDocument(),
      )
    }

    MongoSuggestionRepository(crud).findByUser(UserId("user-1"), limit = 3) shouldContainExactly
      listOf(succeeded, failed)
  }

  @Test
  fun `findByUserAndRestaurant asks for the first page of the given size`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on {
        findByUserIdAndRestaurantIdOrderByCreatedAtDesc(
          "user-1",
          "restaurant-1",
          Pageable.from(0, 50),
        )
      } doReturn listOf(succeeded.toDocument(), failed.toDocument())
    }

    MongoSuggestionRepository(crud)
      .findByUserAndRestaurant(UserId("user-1"), RestaurantId("restaurant-1"), limit = 50)
      .shouldContainExactly(succeeded, failed)
  }

  @Test
  fun `save inserts a new record`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on { existsById("request-1") } doReturn false
    }

    MongoSuggestionRepository(crud).save(succeeded)

    verify(crud).save(succeeded.toDocument())
    verify(crud, never()).update(any())
  }

  @Test
  fun `save replaces a record that already exists`() {
    val crud = mock<MongoCrudSuggestionRepository> {
      on { existsById("request-1") } doReturn true
    }

    MongoSuggestionRepository(crud).save(succeeded)

    verify(crud).update(succeeded.toDocument())
    verify(crud, never()).save(any())
  }

  @Test
  fun `update replaces the stored document`() {
    val crud = mock<MongoCrudSuggestionRepository>()

    MongoSuggestionRepository(crud).update(succeeded)

    verify(crud).update(succeeded.toDocument())
  }

  @Test
  fun `delete removes the document by id`() {
    val crud = mock<MongoCrudSuggestionRepository>()

    MongoSuggestionRepository(crud).delete(succeeded)

    verify(crud).deleteById("request-1")
  }
}
