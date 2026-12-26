import { SimpleRoute } from "../simple-route";
import { ConfirmProposalRoute } from "./confirm-proposal.route";
import { DiscardProposalRoute } from "./discard-proposal.route";
import { GetPastPositiveSuggestionsRoute } from "./get-past-positive-suggestions.route";
import { GetProposalRoute } from "./get-proposal.route";
import { ProposeOrderRoute } from "./propose-order.route";
import { SubmitFeedbackRoute } from "./submit-feedback.route";
import { SuggestMenuItemRoute } from "./suggest-menu-item.route";

export const suggestionRoutes: SimpleRoute<any>[] = [
  new SuggestMenuItemRoute(),
  new SubmitFeedbackRoute(),
  new GetPastPositiveSuggestionsRoute(),
  new ProposeOrderRoute(),
  new GetProposalRoute(),
  new DiscardProposalRoute(),
  new ConfirmProposalRoute(),
];
