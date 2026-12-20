package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.Feedback
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.EngineDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.FeedbackDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.SuggestedMenuItemDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.SuggestionRecordDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.SuggestionResponseDocument
import java.time.Duration
import java.time.Instant

/**
 * Converts between the [SuggestionRecord] aggregate and its [SuggestionRecordDocument]
 * MongoDB representation.
 */
object SuggestionRecordDocumentFactory {

  /**
   * Converts a [SuggestionRecord] to a [SuggestionRecordDocument].
   *
   * @receiver The record to be persisted.
   * @return The corresponding document.
   */
  fun SuggestionRecord.toDocument(): SuggestionRecordDocument = SuggestionRecordDocument(
    id = id.value,
    userId = userId.value,
    restaurantId = restaurantId.value,
    preferences = preferences.map { it.preference },
    menuHash = menuHash,
    engine = EngineDocument(engine.provider, engine.model, engine.promptVersion),
    outcome = outcome.name,
    response = response?.toDocument(),
    attempts = attempts,
    latencyMs = latency.toMillis(),
    createdAt = createdAt.toEpochMilli(),
    feedback = feedback.map { it.toDocument() },
  )

  /**
   * Converts a [SuggestionRecordDocument] back to a [SuggestionRecord].
   *
   * @receiver The stored document.
   * @return The record, or `null` if the document is malformed (unknown enum names, a response
   * that contradicts the outcome, and so on).
   */
  fun SuggestionRecordDocument.toNullableDomain(): SuggestionRecord? = runCatching {
    SuggestionRecord(
      id = SuggestionRequestId(id),
      userId = UserId(userId),
      restaurantId = RestaurantId(restaurantId),
      preferences = preferences.map { UserPreference(it) },
      menuHash = menuHash,
      engine = EngineDescriptor(engine.provider, engine.model, engine.promptVersion),
      outcome = SuggestionOutcome.valueOf(outcome),
      response = response?.toDomain(),
      attempts = attempts,
      latency = Duration.ofMillis(latencyMs),
      createdAt = Instant.ofEpochMilli(createdAt),
      feedback = feedback.map { it.toDomain() },
    )
  }.getOrNull()

  private fun SuggestionResponse.toDocument() = SuggestionResponseDocument(
    rationale = rationale,
    confidence = confidence.name,
    suggestedMenuItems = suggestedMenuItems.map { SuggestedMenuItemDocument(it.itemId, it.reason) },
  )

  private fun SuggestionResponseDocument.toDomain() = SuggestionResponse(
    rationale = rationale,
    confidence = SuggestionConfidence.valueOf(confidence),
    suggestedMenuItems = suggestedMenuItems.map { SuggestedMenuItem(it.itemId, it.reason) },
  )

  private fun Feedback.toDocument() = FeedbackDocument(
    signal = when (signal) {
      FeedbackSignal.Accepted -> FeedbackDocument.ACCEPTED
      FeedbackSignal.Rejected -> FeedbackDocument.REJECTED
      is FeedbackSignal.Rating -> FeedbackDocument.RATING
    },
    stars = (signal as? FeedbackSignal.Rating)?.stars,
    itemId = itemId?.value,
    submittedAt = submittedAt.toEpochMilli(),
  )

  private fun FeedbackDocument.toDomain() = Feedback(
    signal = when (signal) {
      FeedbackDocument.ACCEPTED -> FeedbackSignal.Accepted
      FeedbackDocument.REJECTED -> FeedbackSignal.Rejected
      FeedbackDocument.RATING -> FeedbackSignal.Rating(
        requireNotNull(stars) { "A rating needs stars" },
      )
      else -> error("Unknown feedback signal: $signal")
    },
    itemId = itemId?.let { MenuItemId(it) },
    submittedAt = Instant.ofEpochMilli(submittedAt),
  )
}
