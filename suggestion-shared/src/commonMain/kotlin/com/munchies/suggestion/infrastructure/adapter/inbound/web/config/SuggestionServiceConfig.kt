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

  /** Relative to [SERVICE_PATH], as the next three: `POST` a request to get a proposal of orders. */
  const val PROPOSE_ORDER_PATH = "/proposals"

  /** The proposal `{id}` of the user given by the [USER_ID_QUERY] query parameter. */
  const val GET_PROPOSAL_PATH = "/proposals/{id}"

  const val DISCARD_PROPOSAL_PATH = "/proposals/{id}/discard"

  const val CONFIRM_PROPOSAL_PATH = "/proposals/{id}/confirm"

  /** Query parameter naming the user whose data is read. */
  const val USER_ID_QUERY = "userId"
}
