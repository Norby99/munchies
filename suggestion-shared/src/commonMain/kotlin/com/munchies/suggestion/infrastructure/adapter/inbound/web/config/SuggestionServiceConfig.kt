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
}
