import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  JsSuggestMenuItemAPI,
  SuggestItemRequest,
  SuggestItemResponse,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { SimpleRoute } from "../simple-route";

// The suggestion-service calls an LLM: allow more than the gateway's default upstream timeout.
// Keep it above the service's own `suggestion.llm.timeout-seconds` (30s by default).
const SUGGESTION_TIMEOUT_MS = 45_000;

export class SuggestMenuItemRoute
  extends JsSuggestMenuItemAPI<SuggestItemResponse | ErrorResponse>
  implements SimpleRoute<SuggestItemResponse>
{
  constructor() {
    super();
    let api: JsSuggestMenuItemAPI<any> = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async suggestMenuItem(
    req: SuggestItemRequest,
  ): Promise<SuggestItemResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    return request<SuggestItemResponse>(
      uri + this.path,
      this.method,
      req.toJson(),
      this.parseResponse,
      this.parseError,
      SUGGESTION_TIMEOUT_MS,
    );
  }

  private handler: {
    forward: (
      req: AuthedRequest,
    ) => Promise<SuggestItemResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        // The user id always comes from the JWT: any userId sent by the client is overwritten.
        const suggestReq = this.parseRequest(String(req.body)).addId(
          req.user!!.id,
        );
        return this.suggestMenuItem(suggestReq);
      } catch (err: any) {
        return new ErrorResponse(
          "SuggestMenuItem forward: \n" + String(err),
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
