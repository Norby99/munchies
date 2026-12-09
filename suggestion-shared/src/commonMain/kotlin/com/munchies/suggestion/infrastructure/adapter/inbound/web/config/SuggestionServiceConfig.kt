package com.munchies.suggestion.infrastructure.adapter.inbound.web.config

import kotlin.js.JsExport
import kotlinx.serialization.SerialName

@JsExport
@SerialName("SuggestionServiceConfig")
object SuggestionServiceConfig {
  const val SERVICE_PORT = 8080
  const val SERVICE_PATH = "/suggestion"

  /** Relative to [SERVICE_PATH]; `{id}` is the suggestion id returned with the suggestion. */
  const val SUBMIT_FEEDBACK_PATH = "/{id}/feedback"

  /**
   * Relative to [SERVICE_PATH]: the past positive suggestions of a user at `{restaurantId}`. The
   * user is given by the [USER_ID_QUERY] query parameter, which gateway-service fills from the JWT.
   */
  const val PAST_POSITIVE_SUGGESTIONS_PATH = "/restaurant/{restaurantId}/positive"

  /** Query parameter naming the user whose history is read. */
  const val USER_ID_QUERY = "userId"
}
