package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import io.kotest.assertions.throwables.shouldNotThrow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

class MultipleAttemptSuggestMenuItemUseCaseTest {

  private val command = SuggestMenuItemCommand(
    userId = "user-1",
    restaurantId = "restaurant-1",
    userPreferences = listOf(),
  )

  @Test
  fun getUseCase() {
    val useCase = mock<SuggestMenuItem>()

    MultipleAttemptSuggestMenuItemUseCase(useCase).useCase shouldBe useCase
  }

  @Test
  fun `engine receives correct max attemps`() {
    shouldNotThrow<AssertionError> { MultipleAttemptSuggestMenuItemUseCase(mock(), 10) }
    shouldThrow<AssertionError> { MultipleAttemptSuggestMenuItemUseCase(mock(), 0) }
    shouldThrow<AssertionError> { MultipleAttemptSuggestMenuItemUseCase(mock(), -1) }
  }

  @Test
  fun `returns after one attempt when correct`() {
    val response = SuggestionResponse(
      rationale = "",
      confidence = SuggestionConfidence.HIGH,
      suggestedMenuItems = listOf(),
    )
    val inner: SuggestMenuItem = mock {
      on { execute(command) } doReturn SuggestionSuccess(response)
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command)
      .shouldBeInstanceOf<SuggestionSuccess>()
      .result.shouldBe(response)
    verify(inner).execute(command)
  }

  @Test
  fun `returns timeout when runs out of attempts`() {
    val inner: SuggestMenuItem = mock {
      on { execute(command) } doReturn TimeoutSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe TimeoutSuggestion
    verify(inner, times(3)).execute(command)
  }

  @Test
  fun `retries when the menu is unavailable`() {
    val inner: SuggestMenuItem = mock {
      on { execute(command) } doReturn MenuUnavailableSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe
      MenuUnavailableSuggestion
    verify(inner, times(3)).execute(command)
  }

  @Test
  fun `does not retry when the restaurant is not found`() {
    val inner: SuggestMenuItem = mock {
      on { execute(command) } doReturn RestaurantNotFoundSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe
      RestaurantNotFoundSuggestion
    verify(inner, times(1)).execute(command)
  }
}
