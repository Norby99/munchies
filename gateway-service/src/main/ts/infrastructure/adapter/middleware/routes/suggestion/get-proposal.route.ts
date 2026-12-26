import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  GetProposalAPI,
  OrderProposalResponse,
  SuggestionServiceConfig,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { fillPath } from "../routes";
import { SimpleRoute } from "../simple-route";

/**
 * `GET /suggestion/proposals/{id}`: a customer reads one of their proposals. The user id always comes
 * from the JWT and is forwarded as the `userId` query parameter, so anyone else's is a 404.
 */
export class GetProposalRoute
  extends GetProposalAPI<OrderProposalResponse | ErrorResponse>
  implements SimpleRoute<OrderProposalResponse>
{
  constructor() {
    super();
    let api: GetProposalAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async getProposal(
    id: string,
    userId: string,
  ): Promise<OrderProposalResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    const query = new URLSearchParams({
      [SuggestionServiceConfig.USER_ID_QUERY]: userId,
    });
    // No LLM call behind this endpoint: the default upstream timeout applies.
    return request<OrderProposalResponse>(
      fillPath(uri + this.path, encodeURIComponent(id)) + `?${query}`,
      this.method,
      "",
      this.parseResponse,
      this.parseError,
    );
  }

  private handler: {
    forward: (
      req: AuthedRequest,
    ) => Promise<OrderProposalResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        return this.getProposal(req.params.id, req.user!!.id);
      } catch (err: any) {
        return new ErrorResponse("GetProposal forward: \n" + String(err), 500);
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
