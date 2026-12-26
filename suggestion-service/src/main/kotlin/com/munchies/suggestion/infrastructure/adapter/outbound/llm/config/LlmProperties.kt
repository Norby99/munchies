package com.munchies.suggestion.infrastructure.adapter.outbound.llm.config

import com.munchies.suggestion.domain.model.EngineDescriptor
import io.micronaut.context.annotation.ConfigurationProperties

/**
 * LLM settings bound from the `suggestion.llm` block of `application.yml`.
 *
 * [provider] selects the backend: `gemini` (real suggestions, API key), `ollama` (a local model) or
 * `stub` (no model: tests and offline work). The stub ignores every other setting; the two models
 * share them all except the nested provider blocks.
 */
@ConfigurationProperties("suggestion.llm")
class LlmProperties {
  var provider: String = PROVIDER_OLLAMA
  var temperature: Double = DEFAULT_TEMPERATURE
  var maxOutputTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS

  /** Token limit of order proposals, whose answers are longer than suggestions. */
  var proposalMaxOutputTokens: Int = DEFAULT_PROPOSAL_MAX_OUTPUT_TOKENS
  var timeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS
  var gemini: Gemini = Gemini()
  var ollama: Ollama = Ollama()

  @ConfigurationProperties("gemini")
  class Gemini {
    var apiKey: String = ""
    var model: String = DEFAULT_GEMINI_MODEL
  }

  @ConfigurationProperties("ollama")
  class Ollama {
    var url: String = DEFAULT_OLLAMA_URL
    var model: String = DEFAULT_OLLAMA_MODEL
  }

  companion object {
    const val PROVIDER_GEMINI = "gemini"
    const val PROVIDER_OLLAMA = "ollama"
    const val PROVIDER_STUB = "stub"
    const val DEFAULT_TEMPERATURE = 0.3
    const val DEFAULT_MAX_OUTPUT_TOKENS = 512
    const val DEFAULT_PROPOSAL_MAX_OUTPUT_TOKENS = 2048
    const val DEFAULT_TIMEOUT_SECONDS = 30L
    const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_OLLAMA_URL = "http://localhost:11434"
    const val DEFAULT_OLLAMA_MODEL = "smollm2:135m"
  }
}

/** Names the selected provider and its model, asked with the prompt [promptVersion]. */
internal fun LlmProperties.descriptorFor(promptVersion: String) = EngineDescriptor(
  provider = provider,
  model = if (provider == LlmProperties.PROVIDER_GEMINI) gemini.model else ollama.model,
  promptVersion = promptVersion,
)
