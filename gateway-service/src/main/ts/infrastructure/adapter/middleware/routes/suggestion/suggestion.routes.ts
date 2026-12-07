import { SimpleRoute } from "../simple-route";
import { SubmitFeedbackRoute } from "./submit-feedback.route";
import { SuggestMenuItemRoute } from "./suggest-menu-item.route";

export const suggestionRoutes: SimpleRoute<any>[] = [
  new SuggestMenuItemRoute(),
  new SubmitFeedbackRoute(),
];
