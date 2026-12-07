package com.munchies.suggestion.infrastructure.adapter.inbound.web.config

import com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase
import com.munchies.suggestion.application.usecase.SuggestMenuItemUseCase
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.SuggestionEngine
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class SuggestionBeansTest {

  @Test
  fun `getSuggestionMenuItem creates SuggestMenuItem bean`() {
    val engine = mock<SuggestionEngine>()
    val menuProvider = mock<RestaurantMenuProvider>()
    val service = SuggestionBeans().getSuggestionMenuItem(engine, menuProvider)

    val inner = service.shouldBeInstanceOf<MultipleAttemptSuggestMenuItemUseCase>()
      .useCase.shouldBeInstanceOf<SuggestMenuItemUseCase>()
    inner.engine shouldBe engine
    inner.menuProvider shouldBe menuProvider
  }
}
