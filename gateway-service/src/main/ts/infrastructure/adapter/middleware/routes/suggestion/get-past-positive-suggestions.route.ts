import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  GetPastPositiveSuggestionsAPI,
  GetPastPositiveSuggestionsResponse,
  SuggestionServiceConfig,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { fillPath } from "../routes";
import { SimpleRoute } from "../simple-route";

/**
 * `GET /suggestion/restaurant/{restaurantId}/positive`: the suggestions a customer accepted or
 * rated 4-5 stars at a restaurant. The user id always comes from the JWT and is forwarded as the
 * `userId` query parameter, so a customer only ever reads their own history.
 */
export class GetPastPositiveSuggestionsRoute
  extends GetPastPositiveSuggestionsAPI<
    GetPastPositiveSuggestionsResponse | ErrorResponse
  >
  implements SimpleRoute<GetPastPositiveSuggestionsResponse>
{
  constructor() {
    super();
    let api: GetPastPositiveSuggestionsAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async getPastPositiveSuggestions(
    restaurantId: string,
    userId: string,
  ): Promise<GetPastPositiveSuggestionsResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    const query = new URLSearchParams({
      [SuggestionServiceConfig.USER_ID_QUERY]: userId,
    });
    // No LLM call behind this endpoint: the default upstream timeout applies.
    return request<GetPastPositiveSuggestionsResponse>(
      fillPath(uri + this.path, encodeURIComponent(restaurantId)) + `?${query}`,
      this.method,
      "",
      this.parseResponse,
      this.parseError,
    );
  }

  private handler: {
    forward: (
      req: AuthedRequest,
    ) => Promise<GetPastPositiveSuggestionsResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        return this.getPastPositiveSuggestions(
          req.params.restaurantId,
          req.user!!.id,
        );
      } catch (err: any) {
        return new ErrorResponse(
          "GetPastPositiveSuggestions forward: \n" + String(err),
          500,
        );
      }
    },
    respond: async (req: Request, res: Response) => {
      const result = await this.forward(req as AuthedRequest);
      res.status(result.code).type("json").send(result.toJson());
    },
  };

  forward = this.handler.forward;
  respond = this.handler.respond;
}
