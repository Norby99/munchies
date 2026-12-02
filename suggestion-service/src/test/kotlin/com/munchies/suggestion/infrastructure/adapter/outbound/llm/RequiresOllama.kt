package com.munchies.suggestion.infrastructure.adapter.outbound.llm

import com.munchies.suggestion.infrastructure.adapter.outbound.llm.config.LlmProperties
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/**
 * Marks a test (class or method) that needs a running Ollama instance with the Smol model pulled.
 *
 * Such tests are skipped by default. They run only when the `OLLAMA_TESTS_ENABLED` environment variable is set to
 * `true` (case-insensitive), so a plain `./gradlew test` never depends on a local Ollama:
 * - In CI, `.github/workflows/test.yaml` sets it only when `suggestion-service/` or `suggestion-shared/` changed,
 *   mirroring the condition that starts the Ollama container and pulls the model.
 * - Locally, a developer opts in with `OLLAMA_TESTS_ENABLED=true ./gradlew :suggestion-service:test`, optionally
 *   pointing `OLLAMA_SMOKE_URL` at the instance (see [ollamaTestUrl]).
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@EnabledIfEnvironmentVariable(
  named = "OLLAMA_TESTS_ENABLED",
  matches = "(?i)true",
  disabledReason = "Needs a local Ollama instance; set OLLAMA_TESTS_ENABLED=true to run it",
)
annotation class RequiresOllama

/**
 * Base URL of the Ollama instance used by [RequiresOllama] tests: `OLLAMA_SMOKE_URL` when set, otherwise the
 * application default (the host port mapped by `config/service/docker-compose.yml`).
 */
fun ollamaTestUrl(): String = System.getenv("OLLAMA_SMOKE_URL")?.takeIf { it.isNotBlank() }
  ?: LlmProperties.DEFAULT_OLLAMA_URL
