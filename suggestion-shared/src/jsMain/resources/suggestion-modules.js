// suggestion-modules.js
const generated = require("./munchies-suggestion-shared.js");
const _suggestion = generated.com.munchies.suggestion;
const _inbound = _suggestion.infrastructure.adapter.inbound;
const _outbound = _suggestion.infrastructure.adapter.outbound;
const _dto = _suggestion.infrastructure.adapter.dto;

module.exports = {
  // DTOs
  ConfirmedOrderDTO: _dto.ConfirmedOrderDTO,
  ConfirmProposalDTO: _dto.ConfirmProposalDTO,
  FeedbackDTO: _dto.FeedbackDTO,
  MenuItemDTO: _dto.MenuItemDTO,
  OrderProposalDTO: _dto.OrderProposalDTO,
  PastPositiveSuggestionDTO: _dto.PastPositiveSuggestionDTO,
  ProposedLineDTO: _dto.ProposedLineDTO,
  ProposedOrderDTO: _dto.ProposedOrderDTO,
  ProposeOrderDTO: _dto.ProposeOrderDTO,
  SuggestedMenuItemDTO: _dto.SuggestedMenuItemDTO,
  SuggestionConfidenceDTO: _dto.SuggestionConfidenceDTO,
  SuggestionRequestDTO: _dto.SuggestionRequestDTO,
  SuggestionResponseDTO: _dto.SuggestionResponseDTO,
  UserPreferenceDTO: _dto.UserPreferenceDTO,

  // Config
  SuggestionServiceConfig: _inbound.web.config.SuggestionServiceConfig,

  // API
  SuggestionAPI: _inbound.SuggestionAPI,
  SuggestMenuItemAPI: _inbound.JsSuggestMenuItemAPI,
  SubmitFeedbackAPI: _inbound.JsSubmitFeedbackAPI,
  GetPastPositiveSuggestionsAPI: _inbound.JsGetPastPositiveSuggestionsAPI,
  ProposalAPI: _inbound.ProposalAPI,
  ProposeOrderAPI: _inbound.JsProposeOrderAPI,
  GetProposalAPI: _inbound.JsGetProposalAPI,
  DiscardProposalAPI: _inbound.JsDiscardProposalAPI,
  ConfirmProposalAPI: _inbound.JsConfirmProposalAPI,

  // Request & Deserializer
  SuggestItemRequest: _inbound.request.SuggestItemRequest,
  suggestItemRequestFromJson: _inbound.request.suggestItemRequestFromJson,
  SubmitFeedbackRequest: _inbound.request.SubmitFeedbackRequest,
  submitFeedbackRequestFromJson: _inbound.request.submitFeedbackRequestFromJson,
  ProposeOrderRequest: _inbound.request.ProposeOrderRequest,
  proposeOrderRequestFromJson: _inbound.request.proposeOrderRequestFromJson,
  DiscardProposalRequest: _inbound.request.DiscardProposalRequest,
  discardProposalRequestFromJson: _inbound.request.discardProposalRequestFromJson,
  ConfirmProposalRequest: _inbound.request.ConfirmProposalRequest,
  confirmProposalRequestFromJson: _inbound.request.confirmProposalRequestFromJson,

  // Response & Deserializer
  SuggestItemResponse: _outbound.response.SuggestItemResponse,
  suggestItemResponseFromJson: _outbound.response.suggestItemResponseFromJson,
  getSuggestItemResponseFromJson: _outbound.response.getSuggestItemResponseFromJson,
  SubmitFeedbackResponse: _outbound.response.SubmitFeedbackResponse,
  submitFeedbackResponseFromJson: _outbound.response.submitFeedbackResponseFromJson,
  GetPastPositiveSuggestionsResponse: _outbound.response.GetPastPositiveSuggestionsResponse,
  getPastPositiveSuggestionsResponseFromJson:
    _outbound.response.getPastPositiveSuggestionsResponseFromJson,
  OrderProposalResponse: _outbound.response.OrderProposalResponse,
  orderProposalResponseFromJson: _outbound.response.orderProposalResponseFromJson,
};
