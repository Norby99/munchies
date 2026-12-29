package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.suggestion.application.port.inbound.ConfirmProposal
import com.munchies.suggestion.application.port.inbound.DiscardProposal
import com.munchies.suggestion.application.port.inbound.GetProposal
import com.munchies.suggestion.application.port.inbound.ProposeOrder
import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ConfirmedOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposedLineDTO
import com.munchies.suggestion.infrastructure.adapter.dto.ProposedOrderDTO
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.ProposalMapper.toCommand
import com.munchies.suggestion.infrastructure.adapter.dto.mapper.ProposalMapper.toDTO
import com.munchies.suggestion.infrastructure.adapter.inbound.ProposalAPI
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest
import com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.EngineTimeoutException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.FactoryException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MalformedResponseException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MenuUnavailableException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalConflictException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.RestaurantNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnexpectedException
import com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse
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
import java.time.Instant

/**
 * Order proposals: orders the assistant suggests, which the customer confirms or discards.
 *
 * Reached through gateway-service, which sets the user id from the JWT in every request.
 */
// Every operation is blocking (restaurant-service, the model, MongoDB): keep it off the event loop.
@SerdeImport(ProposeOrderRequest::class)
@SerdeImport(ProposeOrderDTO::class)
@SerdeImport(DiscardProposalRequest::class)
@SerdeImport(ConfirmProposalRequest::class)
@SerdeImport(ConfirmProposalDTO::class)
@SerdeImport(ConfirmedOrderDTO::class)
@SerdeImport(OrderProposalResponse::class)
@SerdeImport(OrderProposalDTO::class)
@SerdeImport(ProposedOrderDTO::class)
@SerdeImport(ProposedLineDTO::class)
@Controller(SuggestionServiceConfig.SERVICE_PATH)
@ExecuteOn(TaskExecutors.BLOCKING)
class ProposalController(
  private val proposeOrder: ProposeOrder,
  private val getProposal: GetProposal,
  private val discardProposal: DiscardProposal,
  private val confirmProposal: ConfirmProposal,
) : ProposalAPI.ProposeOrderAPI<HttpResponse<OrderProposalResponse>>,
  ProposalAPI.GetProposalAPI<HttpResponse<OrderProposalResponse>>,
  ProposalAPI.DiscardProposalAPI<HttpResponse<OrderProposalResponse>>,
  ProposalAPI.ConfirmProposalAPI<HttpResponse<OrderProposalResponse>> {

  @Post(SuggestionServiceConfig.PROPOSE_ORDER_PATH)
  @Operation(
    summary = "Propose orders",
    description =
    "Turns what a customer wants, in their own words, into a proposal of orders to one or more " +
      "restaurants, using only dishes that can be ordered now. Nothing is ordered.",
  )
  @ApiResponse(responseCode = "200", description = "The proposal, which may exceed the budget")
  @ApiResponse(responseCode = "400", description = "Invalid request, e.g. an unknown cuisine")
  @ApiResponse(responseCode = "404", description = "No restaurant found, or none open now")
  @ApiResponse(responseCode = "422", description = "Nothing suitable, or no usable answer")
  @ApiResponse(responseCode = "500", description = "Engine timed out, or proposal not stored")
  @ApiResponse(responseCode = "502", description = "restaurant-service could not be reached")
  override fun proposeOrder(
    @Body request: ProposeOrderRequest,
  ): HttpResponse<OrderProposalResponse> =
    when (val result = proposeOrder.execute(request.dto.toCommand())) {
      is ProposeOrder.Result.Proposed -> result.proposal.toResponse()
      is ProposeOrder.Result.InvalidRequest -> throw FactoryException(result.reason)
      ProposeOrder.Result.NothingAvailable ->
        throw RestaurantNotFoundException("No restaurant has a dish that can be ordered now")
      ProposeOrder.Result.RestaurantsUnavailable ->
        throw MenuUnavailableException("Could not fetch the restaurants or their menus")
      ProposeOrder.Result.NothingSuitable ->
        throw MalformedResponseException("Nothing on the menus suits the request")
      ProposeOrder.Result.UnusableAnswer ->
        throw MalformedResponseException("Engine's response was empty or malformed")
      ProposeOrder.Result.EngineFailed -> throw EngineTimeoutException("Engine timed out")
      ProposeOrder.Result.NotSaved -> throw UnexpectedException("Could not store the proposal")
    }

  @Get(SuggestionServiceConfig.GET_PROPOSAL_PATH)
  @Operation(summary = "Get a proposal", description = "Reads one of the customer's proposals.")
  @ApiResponse(responseCode = "200", description = "The proposal, possibly expired or discarded")
  @ApiResponse(responseCode = "404", description = "No proposal with this id for this user")
  override fun getProposal(
    @PathVariable id: String,
    @QueryValue(SuggestionServiceConfig.USER_ID_QUERY) userId: String,
  ): HttpResponse<OrderProposalResponse> =
    getProposal.execute(userId, id)?.toResponse() ?: throw notFound(id)

  @Post(SuggestionServiceConfig.DISCARD_PROPOSAL_PATH)
  @Operation(
    summary = "Discard a proposal",
    description = "Records that the customer does not want it. Repeating it is harmless.",
  )
  @ApiResponse(responseCode = "200", description = "The discarded proposal")
  @ApiResponse(responseCode = "404", description = "No proposal with this id for this user")
  @ApiResponse(responseCode = "409", description = "The proposal has expired, or is confirmed")
  override fun discardProposal(
    @PathVariable id: String,
    @Body request: DiscardProposalRequest,
  ): HttpResponse<OrderProposalResponse> =
    when (val result = discardProposal.execute(request.userId, id)) {
      is DiscardProposal.Result.Discarded -> result.proposal.toResponse()
      DiscardProposal.Result.ProposalNotFound -> throw notFound(id)
      DiscardProposal.Result.ProposalExpired ->
        throw expired(id)
      DiscardProposal.Result.ProposalConfirmed ->
        throw ProposalConflictException("Proposal $id is confirmed: cancel its orders instead")
    }

  @Post(SuggestionServiceConfig.CONFIRM_PROPOSAL_PATH)
  @Operation(
    summary = "Confirm a proposal",
    description =
    "Places the orders of the chosen restaurants through scheduler-service. The others, and " +
      "those that are refused, can be confirmed later, until the proposal expires.",
  )
  @ApiResponse(
    responseCode = "200",
    description = "The orders were sent. Each one tells whether it was placed",
  )
  @ApiResponse(responseCode = "400", description = "Incomplete details, or wrong restaurants")
  @ApiResponse(responseCode = "404", description = "No proposal with this id for this user")
  @ApiResponse(
    responseCode = "409",
    description = "Expired, discarded, or an order was already sent. Nothing was sent now",
  )
  @ApiResponse(responseCode = "500", description = "Could not be stored. Nothing was sent")
  override fun confirmProposal(
    @PathVariable id: String,
    @Body request: ConfirmProposalRequest,
  ): HttpResponse<OrderProposalResponse> =
    when (val result = confirmProposal.execute(request.dto.toCommand(id))) {
      is ConfirmProposal.Result.Sent -> result.proposal.toResponse()
      is ConfirmProposal.Result.InvalidRequest -> throw FactoryException(result.reason)
      ConfirmProposal.Result.ProposalNotFound -> throw notFound(id)
      ConfirmProposal.Result.ProposalExpired -> throw expired(id)
      ConfirmProposal.Result.ProposalDiscarded ->
        throw ProposalConflictException("Proposal $id was discarded")
      ConfirmProposal.Result.AlreadySent ->
        throw ProposalConflictException("An order of proposal $id was already sent")
      ConfirmProposal.Result.NotSaved ->
        throw UnexpectedException("Could not store the confirmation: no order was sent")
    }

  private fun OrderProposal.toResponse(): HttpResponse<OrderProposalResponse> =
    HttpResponse.ok(OrderProposalResponse(toDTO(Instant.now())))

  private fun expired(id: String) = ProposalConflictException("Proposal $id has expired")

  private fun notFound(id: String) = ProposalNotFoundException("No proposal $id for this user")
}
