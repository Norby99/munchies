import { SimpleRoute } from "../simple-route";
import { SuggestMenuItemRoute } from "./suggest-menu-item.route";

export const suggestionRoutes: SimpleRoute<any>[] = [
  new SuggestMenuItemRoute(),
];
