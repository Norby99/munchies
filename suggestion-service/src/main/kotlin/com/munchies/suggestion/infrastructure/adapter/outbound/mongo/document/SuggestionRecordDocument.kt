package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document

import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.serde.annotation.Serdeable

/**
 * MongoDB document of a [com.munchies.suggestion.domain.model.SuggestionRecord]: one per
 * suggestion request, in the `suggestion_records` collection.
 *
 * @property id The suggestion request id; the primary key.
 * @property preferences The user's preferences, in their original wording.
 * @property menuHash Hash of the menu given to the engine; null when it could not be fetched.
 * @property outcome Name of a [com.munchies.suggestion.domain.model.SuggestionOutcome].
 * @property response The engine's answer; null unless [outcome] is `SUCCESS`.
 * @property createdAt Creation time, in milliseconds since epoch.
 */
@MappedEntity("suggestion_records")
data class SuggestionRecordDocument(
  @field:Id
  val id: String,
  val userId: String,
  val restaurantId: String,
  val preferences: List<String>,
  val menuHash: String?,
  val engine: EngineDocument,
  val outcome: String,
  val response: SuggestionResponseDocument?,
  val attempts: Int,
  val latencyMs: Long,
  val createdAt: Long,
  val feedback: List<FeedbackDocument>,
)

/** The provider, model and prompt version that produced the suggestion. */
@Serdeable
data class EngineDocument(
  val provider: String,
  val model: String,
  val promptVersion: String,
)

/** The engine's answer; [confidence] is the name of a `SuggestionConfidence`. */
@Serdeable
data class SuggestionResponseDocument(
  val rationale: String,
  val confidence: String,
  val suggestedMenuItems: List<SuggestedMenuItemDocument>,
)

@Serdeable
data class SuggestedMenuItemDocument(
  val itemId: String,
  val reason: String,
)

/**
 * One feedback entry.
 *
 * @property signal One of [ACCEPTED], [REJECTED] or [RATING].
 * @property stars The rating, set only when [signal] is [RATING].
 * @property itemId The suggested item the feedback is about; null for the whole suggestion.
 * @property submittedAt Submission time, in milliseconds since epoch.
 */
@Serdeable
data class FeedbackDocument(
  val signal: String,
  val stars: Int?,
  val itemId: String?,
  val submittedAt: Long,
) {
  companion object {
    const val ACCEPTED = "ACCEPTED"
    const val REJECTED = "REJECTED"
    const val RATING = "RATING"
  }
}
