package com.munchies.suggestion.application.usecase

import com.munchies.commons.UUIDEntityId
import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion

/**
 * Fetches the restaurant's menu, then asks the engine for a suggestion over it. Menu failures are
 * reported as [SuggestionResult] variants so callers handle a single result type.
 */
class SuggestMenuItemUseCase(
  val engine: SuggestionEngine,
  val menuProvider: RestaurantMenuProvider,
) : SuggestMenuItem {

  override fun execute(command: SuggestMenuItemCommand): SuggestionResult {
    val restaurantId = RestaurantId(command.restaurantId)
    return when (val menu = menuProvider.getMenu(restaurantId)) {
      is Success -> engine.suggest(
        SuggestionRequest(
          user = UUIDEntityId(command.userId),
          restaurantId = restaurantId,
          menu = menu.items,
          userPreferences = command.userPreferences.map { UserPreference(it) },
        ),
      )
      is RestaurantNotFound -> RestaurantNotFoundSuggestion
      is Unavailable -> MenuUnavailableSuggestion
    }
  }
}
