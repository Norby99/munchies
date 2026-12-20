package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.suggestion.application.port.inbound.GetPastPositiveSuggestions
import com.munchies.suggestion.application.port.inbound.SubmitFeedback
import com.munchies.suggestion.application.port.inbound.SuggestMenuItem
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO
import com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO
import com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestedMenuItemDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionConfidenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO
import com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO
import com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.FeedbackRequestMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.PastPositiveSuggestionMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionRequestMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.SuggestionResponseMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.SuggestionAPI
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
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnexpectedException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnknownSuggestedItemException
import com.munchies.suggestion.infrastructure.adapter.outbound.response.GetPastPositiveSuggestionsResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.SubmitFeedbackResponse
import com.munchies.suggestion.infrastructure.adapter.outbound.response.SuggestItemResponse as WebSuggestItemResponse
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.QueryValue
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import io.micronaut.serde.annotation.SerdeImport
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import jakarta.inject.Inject

@SerdeImport(SuggestionRequestDTO::class)
@SerdeImport(MenuItemDTO::class)
@SerdeImport(UserPreferenceDTO::class)
@SerdeImport(SuggestionResponseDTO::class)
@SerdeImport(SuggestionConfidenceDTO::class)
@SerdeImport(SuggestedMenuItemDTO::class)
@SerdeImport(SuggestItemRequest::class)
@SerdeImport(WebSuggestItemResponse::class)
@SerdeImport(ErrorResponse::class)
@SerdeImport(EngineTimeoutException::class)
@SerdeImport(FactoryException::class)
@SerdeImport(MalformedResponseException::class)
@SerdeImport(UnexpectedException::class)
@SerdeImport(RestaurantNotFoundException::class)
@SerdeImport(MenuUnavailableException::class)
@SerdeImport(FeedbackDTO::class)
@SerdeImport(SubmitFeedbackRequest::class)
@SerdeImport(SubmitFeedbackResponse::class)
@SerdeImport(SuggestionNotFoundException::class)
@SerdeImport(NothingToRateException::class)
@SerdeImport(UnknownSuggestedItemException::class)
@SerdeImport(PastPositiveSuggestionDTO::class)
@SerdeImport(GetPastPositiveSuggestionsResponse::class)
@Controller(
  port = SuggestionServiceConfig.SERVICE_PORT.toString(),
  value = SuggestionServiceConfig.SERVICE_PATH,
)
class SuggestionController(
  @Inject
  private val suggestionService: SuggestMenuItem,
  @Inject
  private val submitFeedback: SubmitFeedback,
  @Inject
  private val getPastPositiveSuggestions: GetPastPositiveSuggestions,
) : SuggestionAPI.SuggestMenuItemAPI<HttpResponse<WebSuggestItemResponse>>,
  SuggestionAPI.SubmitFeedbackAPI<HttpResponse<SubmitFeedbackResponse>>,
  SuggestionAPI.GetPastPositiveSuggestionsAPI<HttpResponse<GetPastPositiveSuggestionsResponse>> {

  // The restaurant-service client and the LLM call are blocking: keep them off the event loop.
  @Post("/")
  @ExecuteOn(TaskExecutors.BLOCKING)
  @Operation(
    summary = "Suggest menu item",
    description =
    "Provides menu item suggestions based on user preferences and the menu of the given " +
      "restaurant, which is fetched from restaurant-service.",
  )
  @ApiResponse(
    responseCode = "200",
    description = "Suggestion generated successfully",
  )
  @ApiResponse(
    responseCode = "404",
    description = "Restaurant not found or it has no menu",
  )
  @ApiResponse(
    responseCode = "422",
    description = "Engine returned malformed or empty suggestion",
  )
  @ApiResponse(
    responseCode = "500",
    description = "Engine timed out or unexpected error",
  )
  @ApiResponse(
    responseCode = "502",
    description = "restaurant-service could not provide the menu",
  )
  override fun suggestMenuItem(
    @Body request: SuggestItemRequest,
  ): HttpResponse<WebSuggestItemResponse> {
    val command = request.dto.toCommand()
    return when (val suggestionResponse = suggestionService.execute(command)) {
      is SuggestionSuccess -> {
        HttpResponse.ok(
          WebSuggestItemResponse(suggestionResponse.result.toDTO(command.suggestionId)),
        )
      }
      is EmptySuggestion -> {
        throw MalformedResponseException("Engine's response was empty")
      }
      is MalformedSuggestion -> {
        throw MalformedResponseException("Engine's response was malformed")
      }
      is RestaurantNotFoundSuggestion -> {
        throw RestaurantNotFoundException("Restaurant not found or it has no menu")
      }
      is MenuUnavailableSuggestion -> {
        throw MenuUnavailableException("Could not fetch the restaurant's menu")
      }
      else -> {
        throw EngineTimeoutException("Engine timed out")
      }
    }
  }

  /**
   * Handles `POST /suggestion/{id}/feedback`.
   *
   * Reached through gateway-service's `SubmitFeedbackRoute`, which overwrites the body's user id
   * with the one from the JWT (see [SubmitFeedbackRequest.addId]), so only the user the suggestion
   * was made for can give feedback on it.
   */
  // Reading and updating the record is blocking MongoDB I/O: keep it off the event loop.
  @Post(SuggestionServiceConfig.SUBMIT_FEEDBACK_PATH)
  @ExecuteOn(TaskExecutors.BLOCKING)
  @Operation(
    summary = "Submit feedback on a suggestion",
    description =
    "Records that the user accepted, rejected or rated a suggestion they received, or one of its " +
      "suggested items.",
  )
  @ApiResponse(responseCode = "200", description = "Feedback recorded")
  @ApiResponse(
    responseCode = "400",
    description = "Unknown signal, or a rating without valid stars",
  )
  @ApiResponse(responseCode = "404", description = "No suggestion with this id for this user")
  @ApiResponse(
    responseCode = "409",
    description = "The suggestion failed, so there is nothing to rate",
  )
  @ApiResponse(responseCode = "422", description = "The item was not among the suggested ones")
  override fun submitFeedback(
    @PathVariable id: String,
    @Body request: SubmitFeedbackRequest,
  ): HttpResponse<SubmitFeedbackResponse> = when (
    submitFeedback.execute(
      request.dto.toCommand(id),
    )
  ) {
    SubmitFeedback.Result.Recorded -> HttpResponse.ok(SubmitFeedbackResponse())
    SubmitFeedback.Result.SuggestionNotFound ->
      throw SuggestionNotFoundException("No suggestion $id for this user")
    SubmitFeedback.Result.NothingToRate ->
      throw NothingToRateException("Suggestion $id failed: there is nothing to rate")
    SubmitFeedback.Result.UnknownItem ->
      throw UnknownSuggestedItemException("Item ${request.dto.itemId} was not suggested in $id")
  }

  /**
   * Handles `GET /suggestion/restaurant/{restaurantId}/positive?userId=...`.
   *
   * Reached through gateway-service's `GetPastPositiveSuggestionsRoute`, which always sets `userId`
   * from the JWT, so a user only reads their own history. An unknown restaurant or a user without
   * history simply gets an empty list.
   */
  // Reading the records is blocking MongoDB I/O: keep it off the event loop.
  @Get(SuggestionServiceConfig.PAST_POSITIVE_SUGGESTIONS_PATH)
  @ExecuteOn(TaskExecutors.BLOCKING)
  @Operation(
    summary = "Get past positive suggestions",
    description =
    "Lists the items suggested to the user at the restaurant that the user accepted or rated 4 " +
      "or 5 stars, newest first, one entry per item.",
  )
  @ApiResponse(responseCode = "200", description = "The list, possibly empty")
  override fun getPastPositiveSuggestions(
    @PathVariable restaurantId: String,
    @QueryValue(SuggestionServiceConfig.USER_ID_QUERY) userId: String,
  ): HttpResponse<GetPastPositiveSuggestionsResponse> = HttpResponse.ok(
    GetPastPositiveSuggestionsResponse(
      getPastPositiveSuggestions.execute(userId, restaurantId).map { it.toDTO() },
    ),
  )
}
