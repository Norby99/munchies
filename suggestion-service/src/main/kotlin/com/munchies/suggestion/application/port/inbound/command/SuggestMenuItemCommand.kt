package com.munchies.suggestion.application.port.inbound.command

import com.munchies.suggestion.domain.model.SuggestionRequestId
import java.time.Instant

/**
 * Input of [com.munchies.suggestion.application.port.inbound.SuggestMenuItem]: who asks, for
 * which restaurant, and with which free-text preferences.
 *
 * The other fields identify the request across its retries, so it is recorded once:
 * @property suggestionId Id of the request and of its record; the client sends it back with its
 * feedback. Created with the command, once per request.
 * @property requestedAt When the request arrived, i.e. when the command was created; the record's
 * latency is measured from it.
 * @property attempt Which attempt this is, from 1; set by
 * [com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase].
 */
data class SuggestMenuItemCommand(
  val userId: String,
  val restaurantId: String,
  val userPreferences: List<String>,
  val suggestionId: String = SuggestionRequestId().value,
  val requestedAt: Instant = Instant.now(),
  val attempt: Int = 1,
)
