package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.repository

import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionRepository
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.SuggestionRecordDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.SuggestionRecordDocumentFactory.toDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.SuggestionRecordDocumentFactory.toNullableDomain
import io.micronaut.context.annotation.Requires
import io.micronaut.data.model.Pageable
import io.micronaut.data.mongodb.annotation.MongoRepository
import io.micronaut.data.repository.CrudRepository
import jakarta.inject.Singleton

/**
 * Micronaut Data Mongo repository contract for low-level CRUD operations on
 * [SuggestionRecordDocument].
 *
 * This interface is used by [MongoSuggestionRepository] as the infrastructure persistence gateway.
 */
@MongoRepository
sealed interface MongoCrudSuggestionRepository : CrudRepository<SuggestionRecordDocument, String> {
  /** The records of [userId], newest first, paged by [pageable]. */
  fun findByUserIdOrderByCreatedAtDesc(
    userId: String,
    pageable: Pageable,
  ): List<SuggestionRecordDocument>

  /** The records of [userId] for [restaurantId], newest first, paged by [pageable]. */
  fun findByUserIdAndRestaurantIdOrderByCreatedAtDesc(
    userId: String,
    restaurantId: String,
    pageable: Pageable,
  ): List<SuggestionRecordDocument>
}

/**
 * Production-only MongoDB-backed implementation of the domain [SuggestionRepository].
 *
 * This adapter maps records to Mongo documents and delegates persistence to
 * [MongoCrudSuggestionRepository]. Malformed documents are skipped, not thrown.
 *
 * @property repository low-level CRUD repository for [SuggestionRecordDocument] entities.
 */
@Singleton
@Requires(env = ["prod"])
class MongoSuggestionRepository(
  private val repository: MongoCrudSuggestionRepository,
) : SuggestionRepository {

  override fun findById(id: SuggestionRequestId): SuggestionRecord? =
    repository.findById(id.value).map { it.toNullableDomain() }.orElse(null)

  override fun findByUser(userId: UserId, limit: Int): List<SuggestionRecord> = repository
    .findByUserIdOrderByCreatedAtDesc(userId.value, Pageable.from(0, limit))
    .mapNotNull { it.toNullableDomain() }

  override fun findByUserAndRestaurant(
    userId: UserId,
    restaurantId: RestaurantId,
    limit: Int,
  ): List<SuggestionRecord> = repository
    .findByUserIdAndRestaurantIdOrderByCreatedAtDesc(
      userId.value,
      restaurantId.value,
      Pageable.from(0, limit),
    )
    .mapNotNull { it.toNullableDomain() }

  /**
   * Inserts [entity], or replaces it if a record with its id already exists. A request retried by
   * [com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase] keeps its
   * id, so saving it after every attempt leaves a single record with the final outcome.
   */
  override fun save(entity: SuggestionRecord) {
    val document = entity.toDocument()
    if (repository.existsById(
        document.id,
      )
    ) {
      repository.update(document)
    } else {
      repository.save(document)
    }
  }

  override fun update(entity: SuggestionRecord) {
    repository.update(entity.toDocument())
  }

  override fun delete(entity: SuggestionRecord) {
    repository.deleteById(entity.id.value)
  }
}
