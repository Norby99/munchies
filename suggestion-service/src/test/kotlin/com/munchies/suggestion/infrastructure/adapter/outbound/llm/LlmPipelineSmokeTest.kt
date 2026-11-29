package com.munchies.suggestion.infrastructure.adapter.outbound.llm

import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.codec.LLMCodec
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.config.LlmEngineBeans
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.config.LlmProperties
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/**
 * Pipeline-only smoke test: runs the real prompt -> Ollama (Smol) -> parser path.
 *
 * It asserts only that the pipeline returns some [SuggestionEngine.SuggestionResult] (a suggestion or a handled
 * error), never on the suggestion's quality: Smol's output is not reliable. Skipped unless `OLLAMA_SMOKE_URL`
 * points to a running Ollama with the model pulled. Gemini is never called from here.
 */
@EnabledIfEnvironmentVariable(named = "OLLAMA_SMOKE_URL", matches = ".+")
class LlmPipelineSmokeTest {

  @Test
  fun `Pipeline answers with a result or a handled error`() {
    val props = LlmProperties().apply {
      ollama.url = System.getenv("OLLAMA_SMOKE_URL")
      timeoutSeconds = SMOKE_TIMEOUT_SECONDS
    }
    val beans = LlmEngineBeans()
    val engine = beans.getLlmEngine(beans.ollamaChatModel(props), LLMCodec())

    val result = engine.suggest(request)

    result.shouldBeInstanceOf<SuggestionEngine.SuggestionResult>()
  }

  private val request = SuggestionRequest(
    user = SuggestionRequestId("smoke-user"),
    restaurantId = RestaurantId("smoke-restaurant"),
    menu = listOf(MenuItem(MenuItemId("item-1"), "Margherita", "Tomato and mozzarella", 8.0)),
    userPreferences = listOf(UserPreference("vegetarian")),
  )

  private companion object {
    const val SMOKE_TIMEOUT_SECONDS = 120L
  }
}
