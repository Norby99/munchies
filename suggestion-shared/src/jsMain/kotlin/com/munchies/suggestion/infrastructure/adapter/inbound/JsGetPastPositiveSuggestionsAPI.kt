package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.commons.domain.port.AuthRole
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.commons.infrastructure.adapter.HttpMethod
import com.munchies.commons.infrastructure.adapter.SimpleAPI
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.errorResponseFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.GetPastPositiveSuggestionsResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.getPastPositiveSuggestionsResponseFromJson
import kotlin.js.JsExport
import kotlin.js.Promise

/**
 * `GET /suggestion/restaurant/{restaurantId}/positive`, as routed by gateway-service for customers.
 * The request has no body: the user id travels as a query parameter set from the JWT.
 */
@JsExport
abstract class JsGetPastPositiveSuggestionsAPI<E : WebResponse<Any>> :
  SuggestionAPI.GetPastPositiveSuggestionsAPI<Promise<E>>,
  SimpleAPI<Nothing, GetPastPositiveSuggestionsResponse>() {
  override fun getMethod(): HttpMethod = HttpMethod.GET
  override fun getPath(): String =
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.PAST_POSITIVE_SUGGESTIONS_PATH

  override fun getPort(): Int = SuggestionServiceConfig.SERVICE_PORT
  override fun getRequiredAuthRole(): AuthRole = AuthRole.CUSTOMER

  abstract override fun getPastPositiveSuggestions(restaurantId: String, userId: String): Promise<E>

  override fun parseRequest(json: String): Nothing = throw UnsupportedOperationException()
  override fun parseResponse(json: String): GetPastPositiveSuggestionsResponse =
    getPastPositiveSuggestionsResponseFromJson(json)
  override fun parseError(json: String): ErrorResponse = errorResponseFromJson(json)
}
