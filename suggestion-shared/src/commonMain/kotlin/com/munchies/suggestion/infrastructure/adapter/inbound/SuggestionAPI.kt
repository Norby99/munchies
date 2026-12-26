package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SuggestItemRequest
import kotlin.js.JsExport

@JsExport
object SuggestionAPI {
  interface SuggestMenuItemAPI<Response> {
    fun suggestMenuItem(request: SuggestItemRequest): Response
  }

  /** Feedback on a suggestion previously returned to the same user. */
  interface SubmitFeedbackAPI<Response> {
    /**
     * @param id The suggestion id returned with the suggestion.
     * @param request The feedback, with the id of the user giving it.
     */
    fun submitFeedback(id: String, request: SubmitFeedbackRequest): Response
  }

  /** The suggestions a user rated positively at one restaurant. */
  interface GetPastPositiveSuggestionsAPI<Response> {
    /**
     * @param restaurantId The restaurant the suggestions were made for.
     * @param userId The user whose history is read; see
     * [com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig.USER_ID_QUERY].
     */
    fun getPastPositiveSuggestions(restaurantId: String, userId: String): Response
  }
}
