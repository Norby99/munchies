// suggestion-modules.js
const generated = require("./munchies-suggestion-shared.js");
const _suggestion = generated.com.munchies.suggestion;
const _inbound = _suggestion.infrastructure.adapter.inbound;
const _outbound = _suggestion.infrastructure.adapter.outbound;
const _dto = _suggestion.infrastructure.adapter.dto;

module.exports = {
  // DTOs
  FeedbackDTO: _dto.FeedbackDTO,
  MenuItemDTO: _dto.MenuItemDTO,
  PastPositiveSuggestionDTO: _dto.PastPositiveSuggestionDTO,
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

  // Request & Deserializer
  SuggestItemRequest: _inbound.request.SuggestItemRequest,
  suggestItemRequestFromJson: _inbound.request.suggestItemRequestFromJson,
  SubmitFeedbackRequest: _inbound.request.SubmitFeedbackRequest,
  submitFeedbackRequestFromJson: _inbound.request.submitFeedbackRequestFromJson,

  // Response & Deserializer
  SuggestItemResponse: _outbound.response.SuggestItemResponse,
  suggestItemResponseFromJson: _outbound.response.suggestItemResponseFromJson,
  getSuggestItemResponseFromJson: _outbound.response.getSuggestItemResponseFromJson,
  SubmitFeedbackResponse: _outbound.response.SubmitFeedbackResponse,
  submitFeedbackResponseFromJson: _outbound.response.submitFeedbackResponseFromJson,
  GetPastPositiveSuggestionsResponse: _outbound.response.GetPastPositiveSuggestionsResponse,
  getPastPositiveSuggestionsResponseFromJson:
    _outbound.response.getPastPositiveSuggestionsResponseFromJson,
};
