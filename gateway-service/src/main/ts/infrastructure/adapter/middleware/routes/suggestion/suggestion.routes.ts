import { SimpleRoute } from "../simple-route";
import { GetPastPositiveSuggestionsRoute } from "./get-past-positive-suggestions.route";
import { SubmitFeedbackRoute } from "./submit-feedback.route";
import { SuggestMenuItemRoute } from "./suggest-menu-item.route";

export const suggestionRoutes: SimpleRoute<any>[] = [
  new SuggestMenuItemRoute(),
  new SubmitFeedbackRoute(),
  new GetPastPositiveSuggestionsRoute(),
];
