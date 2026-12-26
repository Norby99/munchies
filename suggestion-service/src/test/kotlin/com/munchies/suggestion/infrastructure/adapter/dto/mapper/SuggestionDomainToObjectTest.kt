package com.munchies.suggestion.infrastructure.adapter.dto.mapper

import com.munchies.suggestion.application.port.inbound.command.SubmitFeedbackCommand
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestedMenuItemDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionConfidenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO
import com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.FeedbackRequestMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.MenuItemMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.MenuItemMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestedMenuItemMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestedMenuItemMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionConfidenceMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionConfidenceMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionRequestMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionResponseMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionResponseMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.UserPreferenceMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.UserPreferenceMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.FactoryException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

class SuggestionDomainToObjectTest {

  @Test
  fun `MenuItem mapping roundtrip`() {
    val dto = MenuItemDTO(
      id = "item-1",
      name = "Margherita",
      description = "Classic pizza",
      price = 8.5,
    )
    val domain = dto.toDomain()
    domain.id shouldBe MenuItemId("item-1")
    domain.name shouldBe "Margherita"
    domain.description shouldBe "Classic pizza"
    domain.price shouldBe 8.5

    val backToDto = domain.toDTO()
    backToDto shouldBe dto
  }

  @Test
  fun `UserPreference mapping roundtrip`() {
    val dto = UserPreferenceDTO(preference = "vegetarian")
    val domain = dto.toDomain()
    domain.preference shouldBe "vegetarian"

    val backToDto = domain.toDTO()
    backToDto shouldBe dto
  }

  @Test
  fun `SuggestionConfidence mapping roundtrip`() {
    val dto = SuggestionConfidenceDTO(level = "HIGH")
    val domain = dto.toDomain()
    domain shouldBe SuggestionConfidence.HIGH

    val backToDto = domain.toDTO()
    backToDto shouldBe dto
  }

  @Test
  fun `SuggestedMenuItem mapping roundtrip`() {
    val dto = SuggestedMenuItemDTO(itemId = "item-1", reason = "Matches preference")
    val domain = dto.toDomain()
    domain.itemId shouldBe "item-1"
    domain.reason shouldBe "Matches preference"

    val backToDto = domain.toDTO()
    backToDto shouldBe dto
  }

  @Test
  fun `SuggestionRequest maps to command`() {
    val dto = SuggestionRequestDTO(
      userId = "user-123",
      restaurantId = "restaurant-1",
      userPreferences = listOf(
        UserPreferenceDTO(preference = "vegan"),
      ),
    )
    val command = dto.toCommand()
    command.userId shouldBe "user-123"
    command.restaurantId shouldBe "restaurant-1"
    command.userPreferences shouldBe listOf("vegan")
  }

  @Test
  fun `SuggestionResponse mapping roundtrip`() {
    val dto = SuggestionResponseDTO(
      rationale = "Healthy option",
      confidence = SuggestionConfidenceDTO("MEDIUM"),
      suggestedMenuItems = listOf(
        SuggestedMenuItemDTO(itemId = "item-2", reason = "Low calorie"),
      ),
    )
    val domain = dto.toDomain()
    domain.rationale shouldBe "Healthy option"
    domain.confidence shouldBe SuggestionConfidence.MEDIUM
    domain.suggestedMenuItems.size shouldBe 1

    val backToDto = domain.toDTO()
    backToDto shouldBe dto
  }

  @Test
  fun `SuggestionResponse toDTO carries the suggestion id`() {
    val domain = SuggestionResponse(
      rationale = "Healthy option",
      confidence = SuggestionConfidence.MEDIUM,
      suggestedMenuItems = listOf(),
    )

    domain.toDTO("suggestion-1").suggestionId shouldBe "suggestion-1"
  }

  @Test
  fun `request toCommand gives every request its own suggestion id, starting at attempt one`() {
    val dto =
      SuggestionRequestDTO(
        userId = "user-1",
        restaurantId = "restaurant-1",
        userPreferences = listOf(),
      )

    val first = dto.toCommand()
    val second = dto.toCommand()

    first.suggestionId shouldNotBe second.suggestionId
    first.attempt shouldBe 1
  }

  @Test
  fun `feedback toCommand maps every signal, ignoring case`() {
    fun signalOf(signal: String, stars: Int? = null) = FeedbackDTO(
      userId = "user-1",
      signal = signal,
      stars = stars,
    ).toCommand("suggestion-1").signal

    signalOf("ACCEPTED") shouldBe FeedbackSignal.Accepted
    signalOf("rejected") shouldBe FeedbackSignal.Rejected
    signalOf("Rating", stars = 4) shouldBe FeedbackSignal.Rating(4)
  }

  @Test
  fun `feedback toCommand carries the suggestion, the user and the item`() {
    val command = FeedbackDTO(
      userId = "user-1",
      signal = "ACCEPTED",
      itemId = "item-1",
    ).toCommand("suggestion-1")

    command shouldBe SubmitFeedbackCommand(
      "suggestion-1",
      "user-1",
      FeedbackSignal.Accepted,
      "item-1",
    )
  }

  @Test
  fun `feedback toCommand refuses unknown signals and invalid ratings`() {
    listOf(
      FeedbackDTO(userId = "user-1", signal = "SHRUGGED"),
      FeedbackDTO(userId = "user-1", signal = "RATING"),
      FeedbackDTO(userId = "user-1", signal = "RATING", stars = 0),
      FeedbackDTO(userId = "user-1", signal = "RATING", stars = 6),
    ).forEach { dto ->
      shouldThrow<FactoryException> { dto.toCommand("suggestion-1") }
    }
  }
}
