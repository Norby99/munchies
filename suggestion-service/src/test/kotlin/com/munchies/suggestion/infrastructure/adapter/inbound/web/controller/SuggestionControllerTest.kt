package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.application.port.inbound.GetPastPositiveSuggestions
import com.munchies.suggestion.application.port.inbound.SubmitFeedback
import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.application.port.inbound.command.SubmitFeedbackCommand
import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.PastPositiveSuggestion
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionConfidenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO
import com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionResponseMapper.toDomain
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.SuggestItemRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.EngineTimeoutException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.FactoryException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MalformedResponseException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MenuUnavailableException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.NothingToRateException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.RestaurantNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.SuggestionNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnknownSuggestedItemException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Post
import io.micronaut.serde.annotation.SerdeImport
import java.time.Instant
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.findAnnotations
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class SuggestionControllerTest {

  private val request = SuggestItemRequest(
    SuggestionRequestDTO(
      userId = "user-id",
      restaurantId = "restaurant-id",
      userPreferences = listOf(UserPreferenceDTO("vegan")),
    ),
  )

  private val responseDTO = SuggestionResponseDTO(
    rationale = "",
    confidence = SuggestionConfidenceDTO("HIGH"),
    suggestedMenuItems = listOf(),
  )

  private fun controllerReturning(result: SuggestionResult): SuggestionController =
    SuggestionController(
      mock<SuggestMenuItem> {
        on { execute(any()) } doReturn result
      },
      mock<SubmitFeedback>(),
      mock(),
    )

  @Test
  fun `controller is @Controller annotated`() {
    val controller = SuggestionController::class
    controller.findAnnotation<Controller>() shouldNotBe null
  }

  @Test
  fun `controller should have @SerdeImport for DTOs`() {
    val controller = SuggestionController::class
    val serdeImport = controller.findAnnotations<SerdeImport>()
    serdeImport shouldNotBe null
    serdeImport.shouldNotBeEmpty()
  }

  @Test
  fun `controller should pass the request as a command to the use case`() {
    val suggestMenuItem = mock<SuggestMenuItem> {
      on { execute(any()) } doReturn SuggestionSuccess(responseDTO.toDomain())
    }

    val res = SuggestionController(suggestMenuItem, mock(), mock()).suggestMenuItem(request)
    res.status shouldBe HttpStatus.OK

    val captor = argumentCaptor<SuggestMenuItemCommand>()
    verify(suggestMenuItem).execute(captor.capture())
    captor.firstValue.userId shouldBe "user-id"
    captor.firstValue.restaurantId shouldBe "restaurant-id"
    captor.firstValue.userPreferences shouldBe listOf("vegan")
    captor.firstValue.attempt shouldBe 1
  }

  @Test
  fun `controller should return the suggestion id of the request`() {
    val suggestMenuItem = mock<SuggestMenuItem> {
      on { execute(any()) } doReturn SuggestionSuccess(responseDTO.toDomain())
    }

    val res = SuggestionController(suggestMenuItem, mock(), mock()).suggestMenuItem(request)

    val captor = argumentCaptor<SuggestMenuItemCommand>()
    verify(suggestMenuItem).execute(captor.capture())
    res.body()!!.result.suggestionId shouldBe captor.firstValue.suggestionId
  }

  @Test
  fun `controller should return unprocessable entity when engine returns malformed suggestion`() {
    shouldThrow<MalformedResponseException> {
      controllerReturning(MalformedSuggestion).suggestMenuItem(request)
    }
  }

  @Test
  fun `controller should return unprocessable entity when engine returns empty suggestion`() {
    shouldThrow<MalformedResponseException> {
      controllerReturning(EmptySuggestion).suggestMenuItem(request)
    }
  }

  @Test
  fun `controller should return server error when engine returns timeout`() {
    shouldThrow<EngineTimeoutException> {
      controllerReturning(TimeoutSuggestion).suggestMenuItem(request)
    }
  }

  @Test
  fun `controller should return not found when the restaurant is not found`() {
    shouldThrow<RestaurantNotFoundException> {
      controllerReturning(RestaurantNotFoundSuggestion).suggestMenuItem(request)
    }
  }

  @Test
  fun `controller should return bad gateway when the menu is unavailable`() {
    shouldThrow<MenuUnavailableException> {
      controllerReturning(MenuUnavailableSuggestion).suggestMenuItem(request)
    }
  }

  @Test
  fun `controller should return ok when engine returns success`() {
    val res = controllerReturning(SuggestionSuccess(responseDTO.toDomain()))
      .suggestMenuItem(request)
    res.status shouldBe HttpStatus.OK
    res.body() shouldNotBe null
    // The id is the request's, checked in its own test.
    res.body().result.copy(suggestionId = null) shouldBe responseDTO
    res.body().response shouldBe res.body().result
  }

  private val feedbackRequest = SubmitFeedbackRequest(
    FeedbackDTO(userId = "user-1", signal = "accepted", itemId = "item-1"),
  )

  private fun controllerReturning(result: SubmitFeedback.Result) =
    SuggestionController(mock(), mock { on { execute(any()) } doReturn result }, mock())

  @Test
  fun `controller serves feedback under the suggestion path`() {
    SuggestionController::submitFeedback.findAnnotation<Post>()?.value shouldBe
      SuggestionServiceConfig.SUBMIT_FEEDBACK_PATH
  }

  @Test
  fun `controller passes the path id and the feedback body as a command`() {
    val submitFeedback = mock<SubmitFeedback> {
      on { execute(any()) } doReturn SubmitFeedback.Result.Recorded
    }

    val response = SuggestionController(
      mock(),
      submitFeedback,
      mock(),
    ).submitFeedback("suggestion-1", feedbackRequest)

    response.status shouldBe HttpStatus.OK
    verify(submitFeedback).execute(
      SubmitFeedbackCommand(
        suggestionId = "suggestion-1",
        userId = "user-1",
        signal = FeedbackSignal.Accepted,
        itemId = "item-1",
      ),
    )
  }

  @Test
  fun `controller maps each feedback refusal to its exception`() {
    shouldThrow<SuggestionNotFoundException> {
      controllerReturning(
        SubmitFeedback.Result.SuggestionNotFound,
      ).submitFeedback("suggestion-1", feedbackRequest)
    }
    shouldThrow<NothingToRateException> {
      controllerReturning(
        SubmitFeedback.Result.NothingToRate,
      ).submitFeedback("suggestion-1", feedbackRequest)
    }
    shouldThrow<UnknownSuggestedItemException> {
      controllerReturning(
        SubmitFeedback.Result.UnknownItem,
      ).submitFeedback("suggestion-1", feedbackRequest)
    }
  }

  @Test
  fun `controller rejects an invalid feedback signal before reaching the use case`() {
    val submitFeedback = mock<SubmitFeedback>()
    val invalid = SubmitFeedbackRequest(FeedbackDTO(userId = "user-1", signal = "SHRUGGED"))

    shouldThrow<FactoryException> {
      SuggestionController(mock(), submitFeedback, mock()).submitFeedback("suggestion-1", invalid)
    }
    verify(submitFeedback, never()).execute(any())
  }

  @Test
  fun `controller serves past positive suggestions under the restaurant path`() {
    SuggestionController::getPastPositiveSuggestions.findAnnotation<Get>()?.value shouldBe
      SuggestionServiceConfig.PAST_POSITIVE_SUGGESTIONS_PATH
  }

  @Test
  fun `controller returns the past positive suggestions of the user at the restaurant`() {
    val suggestedAt = Instant.parse("2026-12-07T12:00:00Z")
    val getPastPositive = mock<GetPastPositiveSuggestions> {
      on { execute("user-1", "restaurant-1") } doReturn listOf(
        PastPositiveSuggestion(
          itemId = MenuItemId("item-1"),
          reason = "Vegan",
          signal = FeedbackSignal.Rating(5),
          suggestedAt = suggestedAt,
          suggestionId = SuggestionRequestId("suggestion-1"),
        ),
        PastPositiveSuggestion(
          itemId = MenuItemId("item-2"),
          reason = "Light",
          signal = FeedbackSignal.Accepted,
          suggestedAt = suggestedAt,
          suggestionId = SuggestionRequestId("suggestion-1"),
        ),
      )
    }

    val response = SuggestionController(mock(), mock(), getPastPositive)
      .getPastPositiveSuggestions(restaurantId = "restaurant-1", userId = "user-1")

    response.status shouldBe HttpStatus.OK
    response.body().result shouldBe listOf(
      PastPositiveSuggestionDTO(
        itemId = "item-1",
        reason = "Vegan",
        signal = "RATING",
        stars = 5,
        suggestedAt = "2026-12-07T12:00:00Z",
        suggestionId = "suggestion-1",
      ),
      PastPositiveSuggestionDTO(
        itemId = "item-2",
        reason = "Light",
        signal = "ACCEPTED",
        stars = null,
        suggestedAt = "2026-12-07T12:00:00Z",
        suggestionId = "suggestion-1",
      ),
    )
  }
}
