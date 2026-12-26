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
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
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
      on { execute(any()) } doReturn SuggestionSuccess(response)
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command)
      .shouldBeInstanceOf<SuggestionSuccess>()
      .result.shouldBe(response)
    verify(inner).execute(any())
  }

  @Test
  fun `returns timeout when runs out of attempts`() {
    val inner: SuggestMenuItem = mock {
      on { execute(any()) } doReturn TimeoutSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe TimeoutSuggestion
    verify(inner, times(3)).execute(any())
  }

  @Test
  fun `retries when the menu is unavailable`() {
    val inner: SuggestMenuItem = mock {
      on { execute(any()) } doReturn MenuUnavailableSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe
      MenuUnavailableSuggestion
    verify(inner, times(3)).execute(any())
  }

  @Test
  fun `does not retry when the restaurant is not found`() {
    val inner: SuggestMenuItem = mock {
      on { execute(any()) } doReturn RestaurantNotFoundSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command) shouldBe
      RestaurantNotFoundSuggestion
    verify(inner, times(1)).execute(any())
  }

  @Test
  fun `numbers the attempts of one request, keeping its suggestion id`() {
    val inner: SuggestMenuItem = mock {
      on { execute(any()) } doReturn TimeoutSuggestion
    }

    MultipleAttemptSuggestMenuItemUseCase(inner, 3).execute(command)

    val captor = argumentCaptor<SuggestMenuItemCommand>()
    verify(inner, times(3)).execute(captor.capture())
    captor.allValues.map { it.attempt } shouldBe listOf(1, 2, 3)
    captor.allValues.map { it.suggestionId }.toSet() shouldBe setOf(command.suggestionId)
    captor.allValues.map { it.requestedAt }.toSet() shouldBe setOf(command.requestedAt)
  }

  /** Runs a request that always times out, on a clock stopped [elapsed] after it arrived. */
  private fun attemptsMadeAfter(elapsed: Duration): Int {
    var attempts = 0
    val inner: SuggestMenuItem = mock {
      on { execute(any()) } doAnswer {
        attempts++
        TimeoutSuggestion
      }
    }
    val clock = Clock.fixed(command.requestedAt.plus(elapsed), ZoneOffset.UTC)

    MultipleAttemptSuggestMenuItemUseCase(inner, maxAttempts = 3, clock = clock)
      .execute(command) shouldBe TimeoutSuggestion
    return attempts
  }

  @Test
  fun `keeps retrying while the retry window is open`() {
    attemptsMadeAfter(Duration.ofMillis(9_999)) shouldBe 3
  }

  @Test
  fun `starts no new attempt once the retry window has passed`() {
    attemptsMadeAfter(Duration.ofSeconds(10)) shouldBe 1
  }

  @Test
  fun `always makes the first attempt, however late`() {
    attemptsMadeAfter(Duration.ofMinutes(1)) shouldBe 1
  }
}
