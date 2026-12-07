package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.port.SuggestionEngine

interface SuggestMenuItem {
  fun execute(command: SuggestMenuItemCommand): SuggestionEngine.SuggestionResult
}
