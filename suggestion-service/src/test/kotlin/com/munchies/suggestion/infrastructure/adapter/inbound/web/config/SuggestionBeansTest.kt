package com.munchies.suggestion.infrastructure.adapter.inbound.web.config

import com.munchies.suggestion.application.usecase.GetPastPositiveSuggestionsUseCase
import com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase
import com.munchies.suggestion.application.usecase.SubmitFeedbackUseCase
import com.munchies.suggestion.application.usecase.SuggestMenuItemUseCase
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class SuggestionBeansTest {

  @Test
  fun `getSuggestionMenuItem creates SuggestMenuItem bean`() {
    val engine = mock<SuggestionEngine>()
    val menuProvider = mock<RestaurantMenuProvider>()
    val repository = mock<SuggestionRepository>()
    val service = SuggestionBeans().getSuggestionMenuItem(engine, menuProvider, repository)

    val inner = service.shouldBeInstanceOf<MultipleAttemptSuggestMenuItemUseCase>()
      .useCase.shouldBeInstanceOf<SuggestMenuItemUseCase>()
    inner.engine shouldBe engine
    inner.menuProvider shouldBe menuProvider
    inner.repository shouldBe repository
  }

  @Test
  fun `getSubmitFeedback creates the feedback use case on the repository`() {
    val repository = mock<SuggestionRepository>()

    SuggestionBeans().getSubmitFeedback(repository)
      .shouldBeInstanceOf<SubmitFeedbackUseCase>().repository shouldBe repository
  }

  @Test
  fun `getPastPositiveSuggestions creates the use case on the repository`() {
    val repository = mock<SuggestionRepository>()

    SuggestionBeans().getPastPositiveSuggestions(repository)
      .shouldBeInstanceOf<GetPastPositiveSuggestionsUseCase>().repository shouldBe repository
  }
}
