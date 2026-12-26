package com.munchies.suggestion.infrastructure.adapter.inbound

import com.munchies.commons.domain.port.AuthRole
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.commons.infrastructure.adapter.HttpMethod
import com.munchies.commons.infrastructure.adapter.SimpleAPI
import com.munchies.commons.infrastructure.adapter.WebResponse
import com.munchies.commons.infrastructure.adapter.errorResponseFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.submitFeedbackRequestFromJson
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.outbound.response.SubmitFeedbackResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.submitFeedbackResponseFromJson
import kotlin.js.JsExport
import kotlin.js.Promise

/** `POST /suggestion/{id}/feedback`, as routed by gateway-service for customers. */
@JsExport
abstract class JsSubmitFeedbackAPI<E : WebResponse<Any>> :
  SuggestionAPI.SubmitFeedbackAPI<Promise<E>>,
  SimpleAPI<SubmitFeedbackRequest, SubmitFeedbackResponse>() {
  override fun getMethod(): HttpMethod = HttpMethod.POST
  override fun getPath(): String =
    SuggestionServiceConfig.SERVICE_PATH + SuggestionServiceConfig.SUBMIT_FEEDBACK_PATH

  override fun getPort(): Int = SuggestionServiceConfig.SERVICE_PORT
  override fun getRequiredAuthRole(): AuthRole = AuthRole.CUSTOMER

  abstract override fun submitFeedback(id: String, request: SubmitFeedbackRequest): Promise<E>

  override fun parseRequest(json: String): SubmitFeedbackRequest = submitFeedbackRequestFromJson(
    json,
  )
  override fun parseResponse(json: String): SubmitFeedbackResponse =
    submitFeedbackResponseFromJson(json)
  override fun parseError(json: String): ErrorResponse = errorResponseFromJson(json)
}
