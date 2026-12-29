// suggestion-modules.d.ts
import type { com } from "./munchies-suggestion-shared";

export type ConfirmedOrderDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.ConfirmedOrderDTO;
export declare const ConfirmedOrderDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.ConfirmedOrderDTO;

export type ConfirmProposalDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO;
export declare const ConfirmProposalDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.ConfirmProposalDTO;

export type FeedbackDTO = com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO;
export declare const FeedbackDTO: typeof com.munchies.suggestion.infrastructure.adapter.dto.FeedbackDTO;

export type MenuItemDTO = com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO;
export declare const MenuItemDTO: typeof com.munchies.suggestion.infrastructure.adapter.dto.MenuItemDTO;

export type OrderProposalDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO;
export declare const OrderProposalDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.OrderProposalDTO;

export type PastPositiveSuggestionDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO;
export declare const PastPositiveSuggestionDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.PastPositiveSuggestionDTO;

export type ProposedLineDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.ProposedLineDTO;
export declare const ProposedLineDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.ProposedLineDTO;

export type ProposedOrderDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.ProposedOrderDTO;
export declare const ProposedOrderDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.ProposedOrderDTO;

export type ProposeOrderDTO =
  com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO;
export declare const ProposeOrderDTO: typeof
  com.munchies.suggestion.infrastructure.adapter.dto.ProposeOrderDTO;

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

export type ProposalAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.ProposalAPI;
export declare const ProposalAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.ProposalAPI;

export type ProposeOrderAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsProposeOrderAPI;
export declare const ProposeOrderAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsProposeOrderAPI;

export type GetProposalAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsGetProposalAPI;
export declare const GetProposalAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsGetProposalAPI;

export type DiscardProposalAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsDiscardProposalAPI;
export declare const DiscardProposalAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsDiscardProposalAPI;

export type ConfirmProposalAPI =
  com.munchies.suggestion.infrastructure.adapter.inbound.JsConfirmProposalAPI;
export declare const ConfirmProposalAPI: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.JsConfirmProposalAPI;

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

export type ProposeOrderRequest =
  com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest;
export declare const ProposeOrderRequest: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.ProposeOrderRequest;

export declare const proposeOrderRequestFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.proposeOrderRequestFromJson;

export type DiscardProposalRequest =
  com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest;
export declare const DiscardProposalRequest: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.DiscardProposalRequest;

export declare const discardProposalRequestFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.discardProposalRequestFromJson;

export type ConfirmProposalRequest =
  com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest;
export declare const ConfirmProposalRequest: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.ConfirmProposalRequest;

export declare const confirmProposalRequestFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.inbound.request.confirmProposalRequestFromJson;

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

export type OrderProposalResponse =
  com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse;
export declare const OrderProposalResponse: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.OrderProposalResponse;

export declare const orderProposalResponseFromJson: typeof
  com.munchies.suggestion.infrastructure.adapter.outbound.response.orderProposalResponseFromJson;
