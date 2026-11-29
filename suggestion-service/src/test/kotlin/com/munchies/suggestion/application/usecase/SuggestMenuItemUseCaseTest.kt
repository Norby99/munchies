package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class SuggestMenuItemUseCaseTest {

  private val command = SuggestMenuItemCommand(
    userId = "user-1",
    restaurantId = "restaurant-1",
    userPreferences = listOf("vegan"),
  )

  private val menu = listOf(
    MenuItem(id = MenuItemId("item-1"), name = "Salad", description = "Green", price = 7.5),
  )

  private val response = SuggestionResponse(
    rationale = "test",
    confidence = SuggestionConfidence.HIGH,
    suggestedMenuItems = listOf(),
  )

  @Test
  fun `execute fetches the menu and passes it to the engine`() {
    val menuProvider: RestaurantMenuProvider = mock {
      on { getMenu(RestaurantId("restaurant-1")) } doReturn Success(menu)
    }
    val engine: SuggestionEngine = mock {
      on { suggest(any()) } doReturn SuggestionSuccess(response)
    }

    val result = SuggestMenuItemUseCase(engine, menuProvider).execute(command)

    result.shouldBeInstanceOf<SuggestionSuccess>().result shouldBe response
    val captor = argumentCaptor<SuggestionRequest>()
    verify(engine).suggest(captor.capture())
    captor.firstValue.user.value shouldBe "user-1"
    captor.firstValue.restaurantId shouldBe RestaurantId("restaurant-1")
    captor.firstValue.menu shouldBe menu
    captor.firstValue.userPreferences shouldBe listOf(UserPreference("vegan"))
  }

  @Test
  fun `execute returns restaurant not found without calling the engine`() {
    val menuProvider: RestaurantMenuProvider = mock {
      on { getMenu(any()) } doReturn RestaurantNotFound
    }
    val engine = mock<SuggestionEngine>()

    SuggestMenuItemUseCase(engine, menuProvider).execute(command) shouldBe
      RestaurantNotFoundSuggestion
    verify(engine, never()).suggest(any())
  }

  @Test
  fun `execute returns menu unavailable without calling the engine`() {
    val menuProvider: RestaurantMenuProvider = mock {
      on { getMenu(any()) } doReturn Unavailable
    }
    val engine = mock<SuggestionEngine>()

    SuggestMenuItemUseCase(engine, menuProvider).execute(command) shouldBe MenuUnavailableSuggestion
    verify(engine, never()).suggest(any())
  }
}
