// suggestion-modules.d.ts
import type { com } from "./munchies-suggestion-shared";

export type FeedbackDTO = com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO;
export declare const FeedbackDTO: typeof com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO;

export type MenuItemDTO = com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO;
export declare const MenuItemDTO: typeof com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO;

export type PastPositiveSuggestionDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO;
export declare const PastPositiveSuggestionDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO;

export type SuggestedMenuItemDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestedMenuItemDTO;
export declare const SuggestedMenuItemDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestedMenuItemDTO;

export type SuggestionConfidenceDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionConfidenceDTO;
export declare const SuggestionConfidenceDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionConfidenceDTO;

export type SuggestionRequestDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO;
export declare const SuggestionRequestDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionRequestDTO;

export type SuggestionResponseDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO;
export declare const SuggestionResponseDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.SuggestionResponseDTO;

export type UserPreferenceDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO;
export declare const UserPreferenceDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.UserPreferenceDTO;

export declare const SuggestionServiceConfig: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.web.config.SuggestionServiceConfig;

export type SuggestionAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.SuggestionAPI;
export declare const SuggestionAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.SuggestionAPI;

export type SuggestMenuItemAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsSuggestMenuItemAPI;
export declare const SuggestMenuItemAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsSuggestMenuItemAPI;

export type SubmitFeedbackAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsSubmitFeedbackAPI;
export declare const SubmitFeedbackAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsSubmitFeedbackAPI;

export type GetPastPositiveSuggestionsAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsGetPastPositiveSuggestionsAPI;
export declare const GetPastPositiveSuggestionsAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsGetPastPositiveSuggestionsAPI;

export type SuggestItemRequest =
  com.munchies.suggestion.infrastructure.adapter.inbound.request.SuggestItemRequest;
export declare const SuggestItemRequest: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.SuggestItemRequest;

export declare const suggestItemRequestFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.suggestItemRequestFromJson;

export type SubmitFeedbackRequest =
  com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest;
export declare const SubmitFeedbackRequest: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.SubmitFeedbackRequest;

export declare const submitFeedbackRequestFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.submitFeedbackRequestFromJson;

export type SuggestItemResponse =
  com.munchies.suggestion.infrastructure.adapter.outbound.response.SuggestItemResponse;
export declare const SuggestItemResponse: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.SuggestItemResponse;

export declare const suggestItemResponseFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.suggestItemResponseFromJson;
export declare const getSuggestItemResponseFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.getSuggestItemResponseFromJson;

export type SubmitFeedbackResponse =
  com.munchies.suggestion.infrastructure.adapter.outbound.response.SubmitFeedbackResponse;
export declare const SubmitFeedbackResponse: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.SubmitFeedbackResponse;

export declare const submitFeedbackResponseFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.submitFeedbackResponseFromJson;

export type GetPastPositiveSuggestionsResponse =
  com.munchies.suggestion.infrastructure.adapter.outbound.response.GetPastPositiveSuggestionsResponse;
export declare const GetPastPositiveSuggestionsResponse: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.GetPastPositiveSuggestionsResponse;

export declare const getPastPositiveSuggestionsResponseFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.getPastPositiveSuggestionsResponseFromJson;
