package com.munchies.suggestion.application.port.inbound.command

import com.munchies.suggestion.domain.model.FeedbackSignal

/**
 * Input of [com.munchies.suggestion.application.port.inbound.SubmitFeedback].
 *
 * @property suggestionId The suggestion the feedback is about.
 * @property userId The user giving the feedback.
 * @property signal Accepted, rejected or a rating.
 * @property itemId The suggested item the feedback is about; null for the whole suggestion.
 */
data class SubmitFeedbackCommand(
  val suggestionId: String,
  val userId: String,
  val signal: FeedbackSignal,
  val itemId: String? = null,
)
