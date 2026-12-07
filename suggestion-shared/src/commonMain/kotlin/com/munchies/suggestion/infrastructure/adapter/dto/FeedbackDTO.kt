package com.munchies.suggestion.infrastructure.adapter.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Feedback of a user on a suggestion they received.
 *
 * @property userId The user giving the feedback; only the user the suggestion was made for may.
 * @property signal `ACCEPTED`, `REJECTED` or `RATING`.
 * @property stars The rating, from 1 to 5; required when [signal] is `RATING`, ignored otherwise.
 * @property itemId The suggested item the feedback is about; omit it for the whole suggestion.
 */
@JsExport
@Serializable
@SerialName("FeedbackDTO")
data class FeedbackDTO(
  val userId: String,
  val signal: String,
  val stars: Int? = null,
  val itemId: String? = null,
)
